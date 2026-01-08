// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect


import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.result.SqlType
import com.kit.dbsync.core.gen.result.support.GenContext
import com.kit.dbsync.core.gen.result.support.GenParams
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex

interface Dialect {
    /**
     * 处理SQL关键字
     */
    fun translateIfIsKeyword(mayBeKeywordWord: String): String
    /**
     * 保存到本地文件内容时处理转义字符
     */
    fun translateEscapeCharsWhenStorage(value: Any, columnType: TableColumnType,context: GenContext): String


    /**
     * 生成ddl语句
     * @param sqlType sql类型
     * @param params 参数
     */
    fun genDdlSql(sqlType: SqlType<*>, context: GenContext ,params: GenParams): String


    /**
     * 查询索引
     */
    fun queryIndex(sqlTemplate: SqlTemplate,table: Table,schemaName: String?, env: Env): List<TableIndex>{
        return emptyList()
    }
}
