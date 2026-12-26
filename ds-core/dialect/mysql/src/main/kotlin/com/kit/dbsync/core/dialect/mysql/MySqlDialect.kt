// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.dialect.mysql

import cn.hutool.core.date.DateTime
import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.mysql.cmd.MySqlQueryTableCmd
import com.kit.dbsync.core.dialect.mysql.cmd.MysqlQueryColumnCmd
import com.kit.dbsync.core.dialect.mysql.cmd.MysqlQueryForeignKeyCmd
import com.kit.dbsync.core.dialect.mysql.cmd.MysqlQueryFunctionCmd
import com.kit.dbsync.core.dialect.mysql.cmd.MysqlQueryViewCmd
import com.kit.dbsync.core.dialect.mysql.cmd.MysqlQueryIndexCmd
import com.kit.dbsync.core.dialect.mysql.cmd.MysqlQueryProcedureCmd
import com.kit.dbsync.core.dialect.mysql.cmd.MysqlQueryTriggerCmd
import com.kit.dbsync.core.dialect.mysql.sql.*
import com.kit.dbsync.core.dialect.mysql.utils.MysqlRoutineDdl
import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.NewAndOldDbFunctionPair
import com.kit.dbsync.core.result.NewAndOldDbViewPair
import com.kit.dbsync.core.result.NewAndOldProcedurePair
import com.kit.dbsync.core.result.NewAndOldTableTriggerPair
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.result.support.GenContext
import com.kit.dbsync.core.result.support.GenParams
import com.kit.dbsync.core.utils.Lookup
import com.kit.dbsync.core.utils.Option
import com.kit.dbsync.core.utils.Some
import com.kit.dbsync.core.utils.toHexStringFast
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

//private const val DATE_FORMAT_PATTERN_FOR_SQL = "%Y-%m-%d %H:%i:%s"
private const val DATE_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"

//private const val TIMESTAMP_FORMAT_PATTERN_FOR_SQL = "%Y-%m-%d %H:%i:%s"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"


@Suppress("UNUSED")
open class MySqlDialect : Dialect {
    /**
     * SQL关键字转义符号
     */
    override val keywordQuote = '`' to '`'

    /**
     * Druid数据库类型
     */
    override val dbType = DbType.mysql

    override val supportedIndexAttrs: List<Lookup<TableIndex, *>> = listOf(
        TableIndex.COMMON_HAS_EXPRESSION,
        TableIndex.COMMON_REMARKS,
        TableIndex.MYSQL_IS_PREFIX,
    )

    /**
     * 处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: Any, columnType: TableColumnType, context: GenContext): String {
        if (value is Number) {
            return value.toString()
        }
        if (value is Boolean) {
            return if (value) "1" else "0"
        }
        if (value is ByteArray) {
            if (value.isEmpty()) {
                return "''"
            }
            return "0x" + value.toHexStringFast(context.sqlOutputStyle)
        }
        if (value is Date) {
            if ("year".equals(columnType.name, true)) {
                return "'${DateTime.of(value).year()}'"
            }
            if ("date".equals(columnType.name, true)) {
                val dateStr = DateTime.of(value).toString(DATE_FORMAT_PATTERN_FOR_JAVA)
                return "'$dateStr'"
            }
            if (columnType.name.contains("timestamp", true) || columnType.name.contains("datetime", true)) {
                val timestampFormatForJava = genTimestampFormatByScale(columnType.scale)
                val timestampStr = DateTimeFormatter.ofPattern(timestampFormatForJava)
                    .format(LocalDateTime.ofInstant(value.toInstant(), ZoneId.systemDefault()))
                return "'$timestampStr'"
            }
        } else if (value is LocalDateTime) {
            if (columnType.name.contains("timestamp", true) || columnType.name.contains("datetime", true)) {
                val timestampFormatForJava = genTimestampFormatByScale(columnType.scale)
                val timestampStr = DateTimeFormatter.ofPattern(timestampFormatForJava)
                    .format(value)
                return "'$timestampStr'"
            }
        }

        val valueStr = value.toString()

        val str = valueStr.replace(
            "[\r\n'\\\\]".toRegex()
        ) {
            when (it.value) {
                "\r" -> "\\r"
                "\n" -> "\\n"
                "\\" -> "\\\\"
                "'" -> "''"
                else -> it.value
            }
        }
        return "'${str}'"
    }

    /**
     * 生成sql语句
     * @param sqlType sql类型
     * @param params 参数
     */
    override fun genSql(
        sqlType: SqlType<*>,
        sqlGenerator: SqlGenerator,
        params: GenParams
    ): Option<SqlBuilder> {
        return when (sqlType) {
            SqlType.ADD_COLUMN -> MysqlColumnAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_COLUMN -> MysqlColumnModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_INDEX -> MysqlIndexCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_INDEX -> MysqlIndexModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.DROP_INDEX -> MysqlIndexDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_FOREIGN_KEY -> MysqlForeignKeyAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.DROP_FOREIGN_KEY -> MysqlForeignKeyDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_FOREIGN_KEY -> {
                val (newForeignKey,oldForeignKey) = params.getChangedItem(sqlType)
                MysqlForeignKeyAddSqlBuilder(sqlGenerator, newForeignKey)
                    .apply {
                        prefixBuilder = MysqlForeignKeyDropSqlBuilder(sqlGenerator, oldForeignKey)
                    }
            }
            SqlType.MODIFY_TABLE_COMMENT -> MysqlTableCommentModifySqlBuilder(
                sqlGenerator,
                params.getChangedItem(sqlType)
            )

            SqlType.CREATE_TABLE -> MysqlTableCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))

            // ---- 例程 / 视图 / 触发器（MySQL 无序列，走 else 返回 None） ----
            SqlType.ADD_FUNCTION -> MysqlRoutineDdl.createFunction(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_FUNCTION -> MysqlRoutineDdl.dropFunction(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_FUNCTION -> {
                val (newFn, oldFn) = params.getChangedItem<NewAndOldDbFunctionPair>(sqlType)
                MysqlRoutineDdl.modifyFunction(newFn, oldFn, sqlGenerator)
            }
            SqlType.ADD_PROCEDURE -> MysqlRoutineDdl.createProcedure(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_PROCEDURE -> MysqlRoutineDdl.dropProcedure(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_PROCEDURE -> {
                val (newP, oldP) = params.getChangedItem<NewAndOldProcedurePair>(sqlType)
                MysqlRoutineDdl.modifyProcedure(newP, oldP, sqlGenerator)
            }
            SqlType.ADD_VIEW -> MysqlRoutineDdl.createView(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_VIEW -> MysqlRoutineDdl.dropView(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_VIEW -> {
                val (newV, oldV) = params.getChangedItem<NewAndOldDbViewPair>(sqlType)
                MysqlRoutineDdl.modifyView(newV, oldV, sqlGenerator)
            }
            SqlType.ADD_TRIGGER -> MysqlRoutineDdl.createTrigger(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_TRIGGER -> MysqlRoutineDdl.dropTrigger(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_TRIGGER -> {
                val (newT, oldT) = params.getChangedItem<NewAndOldTableTriggerPair>(sqlType)
                MysqlRoutineDdl.modifyTrigger(newT, oldT, sqlGenerator)
            }
            else -> return super.genSql(sqlType, sqlGenerator, params)
        }.let { Some(it) }
    }

    private fun genTimestampFormatByScale(scale: Int): String {
        if (scale <= 0) {
            return TIMESTAMP_FORMAT_PATTERN_FOR_JAVA
        }
        return (TIMESTAMP_FORMAT_PATTERN_FOR_JAVA + "." + "S".repeat(scale))
    }


    /**
     * 查询表及其注释
     */
    override fun queryTables(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<LiteTable> {
        return MySqlQueryTableCmd(sqlQuery, tableNameSpace).execute()
    }

    /**
     * 查询索引
     */
    override fun queryIndex(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableIndex> {
        return MysqlQueryIndexCmd(sqlQuery, tableNameSpace, this).execute()
    }


    /**
     * 查询外键
     */
    override fun queryForeignKeys(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableForeignKey> {
        return MysqlQueryForeignKeyCmd(sqlQuery, tableNameSpace).execute()
    }


    /**
     * 查询存储过程
     */
    override fun queryProcedures(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbProcedure> {
        return MysqlQueryProcedureCmd(sqlQuery, tableNameSpace).execute()
    }

    /**
     * 查询触发器
     */
    override fun queryTriggers(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableTrigger> {
        return MysqlQueryTriggerCmd(sqlQuery, tableNameSpace).execute()
    }
    /**
     * 查询函数
     */
    override fun queryFunctions(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbFunction> {
        return MysqlQueryFunctionCmd(sqlQuery, tableNameSpace).execute()
    }
    /**
     * 查询视图
     */
    override fun queryViews(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbView> {
        return MysqlQueryViewCmd(sqlQuery, tableNameSpace).execute()
    }




    /**
     * 查询表字段
     */
    override fun queryColumns(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableColumn> {
        return MysqlQueryColumnCmd(sqlQuery, tableNameSpace, this).execute()
    }
}
