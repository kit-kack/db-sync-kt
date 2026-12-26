package com.kit.dbsync.core.dialect.oracle

import cn.hutool.core.date.DateTime
import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQueryColumnCmd
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQueryForeignKeyCmd
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQueryFunctionCmd
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQuerySequenceCmd
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQueryViewCmd
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQueryIndexCmd
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQueryProcedureCmd
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQueryTriggerCmd
import com.kit.dbsync.core.dialect.oracle.cmd.OracleQueryTableCmd
import com.kit.dbsync.core.dialect.oracle.sql.*
import com.kit.dbsync.core.dialect.oracle.utils.OracleRoutineDdl
import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.NewAndOldDbFunctionPair
import com.kit.dbsync.core.result.NewAndOldDbSequencePair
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

private const val DATE_FORMAT_PATTERN_FOR_SQL = "YYYY-MM-DD HH24:MI:SS"
private const val DATE_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_SQL = "YYYY-MM-DD HH24:MI:SS"
private const val TIMESTAMP_FORMAT_PATTERN_FOR_JAVA = "yyyy-MM-dd HH:mm:ss"

@Suppress("SqlDialectInspection")
open class OracleDialect : Dialect {
    /**
     * SQL关键字转义符号
     */
    override val keywordQuote = '"' to '"'

    /**
     * Druid数据库类型
     */
    override val dbType = DbType.oracle

    override val supportedIndexAttrs: List<Lookup<TableIndex, *>> = listOf(
        TableIndex.COMMON_HAS_EXPRESSION,
        TableIndex.ORACLE_SUFFIX_PARAMS,
        TableIndex.COMMON_IS_GENERATED,
    )

    /**
     * 保存到本地文件内容时处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(
        value: Any,
        columnType: TableColumnType,
        context: GenContext
    ): String {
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
            return "${context.style("hextoraw")}(" + value.toHexStringFast(context.sqlOutputStyle) + ")"
        }
        if (value is Date) {
            if ("date".equals(columnType.name, true)) {
                return "${context.style("to_date")}('${
                    DateTime.of(value).toString(DATE_FORMAT_PATTERN_FOR_JAVA)
                }','${DATE_FORMAT_PATTERN_FOR_SQL}')"
            }
            if (columnType.name.contains("timestamp", true)) {
                val (timestampFormatForJava, timestampFormatForSql) = genTimestampFormatByScale(columnType.scale)
                return "${context.style("to_timestamp")}('${
                    DateTimeFormatter.ofPattern(timestampFormatForJava)
                        .format(LocalDateTime.ofInstant(value.toInstant(), ZoneId.systemDefault()))
                }','${timestampFormatForSql}')"
            }
        }

        val valueStr = value.toString()

        val chr = context.style("chr")
        val str = valueStr.replace(
            "[\r\n\t']".toRegex()
        ) {
            when (it.value) {
                "\r" -> "' || ${chr}(13) || '"
                "\n" -> "' || ${chr}(10) || '"
                "\t" -> "' || ${chr}(9) || '"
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
            SqlType.ADD_COLUMN -> OracleColumnAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_COLUMN -> OracleColumnModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_INDEX -> OracleIndexCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_INDEX -> {
                val (newIndex,oldIndex) = params.getChangedItem(sqlType)
                OracleIndexCreateSqlBuilder(sqlGenerator, newIndex)
                    .apply {
                        prefixBuilder = OracleIndexDropSqlBuilder(sqlGenerator, oldIndex)
                    }
            }
            SqlType.DROP_INDEX -> OracleIndexDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_FOREIGN_KEY -> OracleForeignKeyAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.DROP_FOREIGN_KEY -> OracleForeignKeyDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_FOREIGN_KEY -> {
                val (newForeignKey,oldForeignKey) = params.getChangedItem(sqlType)
                OracleForeignKeyAddSqlBuilder(sqlGenerator, newForeignKey)
                    .apply {
                        prefixBuilder = OracleForeignKeyDropSqlBuilder(sqlGenerator, oldForeignKey)
                    }
            }
            SqlType.MODIFY_TABLE_COMMENT -> OracleTableCommentModifySqlBuilder(
                sqlGenerator,
                params.getChangedItem(sqlType)
            )

            SqlType.CREATE_TABLE -> OracleTableCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            // ---- 例程 / 视图 / 触发器 / 序列 ----
            SqlType.ADD_FUNCTION -> OracleRoutineDdl.createFunction(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_FUNCTION -> OracleRoutineDdl.dropFunction(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_FUNCTION -> {
                val (newFn, oldFn) = params.getChangedItem<NewAndOldDbFunctionPair>(sqlType)
                OracleRoutineDdl.modifyFunction(newFn, oldFn, sqlGenerator)
            }
            SqlType.ADD_PROCEDURE -> OracleRoutineDdl.createProcedure(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_PROCEDURE -> OracleRoutineDdl.dropProcedure(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_PROCEDURE -> {
                val (newP, oldP) = params.getChangedItem<NewAndOldProcedurePair>(sqlType)
                OracleRoutineDdl.modifyProcedure(newP, oldP, sqlGenerator)
            }
            SqlType.ADD_VIEW -> OracleRoutineDdl.createView(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_VIEW -> OracleRoutineDdl.dropView(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_VIEW -> {
                val (newV, oldV) = params.getChangedItem<NewAndOldDbViewPair>(sqlType)
                OracleRoutineDdl.modifyView(newV, oldV, sqlGenerator)
            }
            SqlType.ADD_TRIGGER -> OracleRoutineDdl.createTrigger(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_TRIGGER -> OracleRoutineDdl.dropTrigger(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_TRIGGER -> {
                val (newT, oldT) = params.getChangedItem<NewAndOldTableTriggerPair>(sqlType)
                OracleRoutineDdl.modifyTrigger(newT, oldT, sqlGenerator)
            }
            SqlType.ADD_SEQUENCE -> OracleRoutineDdl.createSequence(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_SEQUENCE -> OracleRoutineDdl.dropSequence(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_SEQUENCE -> {
                val (newS, oldS) = params.getChangedItem<NewAndOldDbSequencePair>(sqlType)
                OracleRoutineDdl.modifySequence(newS, oldS, sqlGenerator)
            }
            else -> return super.genSql(sqlType, sqlGenerator, params)
        }.let { Some(it) }
    }

    private fun genTimestampFormatByScale(scale: Int): Pair<String, String> {
        // scale 为 -1 表示元数据没有取到小数秒精度，此时按“不含小数秒”处理，
        // 不能直接给 repeat() 传负数（会抛 IllegalArgumentException）
        if (scale <= 0) {
            return TIMESTAMP_FORMAT_PATTERN_FOR_JAVA to TIMESTAMP_FORMAT_PATTERN_FOR_SQL
        }
        // 注意必须用 'S'（fraction-of-second，位数由重复次数决定）：'n' 是 nano-of-second，
        // 无论 scale 多少都会输出 9 位（如 .329158000），与 TO_TIMESTAMP 的 FF{scale} 不匹配
        return (TIMESTAMP_FORMAT_PATTERN_FOR_JAVA + "." + "S".repeat(scale)) to ("$TIMESTAMP_FORMAT_PATTERN_FOR_SQL.FF$scale")
    }

    /**
     * 查询表及其注释
     */
    override fun queryTables(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<LiteTable> {
        return OracleQueryTableCmd(sqlQuery, tableNameSpace).execute()
    }

    /**
     * 查询索引
     */
    override fun queryIndex(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableIndex> {
        return OracleQueryIndexCmd(sqlQuery, tableNameSpace, this).execute()
    }

    /**
     * 查询外键
     */
    override fun queryForeignKeys(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableForeignKey> {
        return OracleQueryForeignKeyCmd(sqlQuery, tableNameSpace).execute()
    }


    /**
     * 查询存储过程
     */
    override fun queryProcedures(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbProcedure> {
        return OracleQueryProcedureCmd(sqlQuery, tableNameSpace).execute()
    }

    /**
     * 查询触发器
     */
    override fun queryTriggers(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableTrigger> {
        return OracleQueryTriggerCmd(sqlQuery, tableNameSpace).execute()
    }
    /**
     * 查询函数
     */
    override fun queryFunctions(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbFunction> {
        return OracleQueryFunctionCmd(sqlQuery, tableNameSpace).execute()
    }
    /**
     * 查询视图
     */
    override fun queryViews(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbView> {
        return OracleQueryViewCmd(sqlQuery, tableNameSpace).execute()
    }
    /**
     * 查询序列
     */
    override fun querySequences(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbSequence> {
        return OracleQuerySequenceCmd(sqlQuery, tableNameSpace).execute()
    }



    /**
     * 查询表字段
     */
    override fun queryColumns(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableColumn> {
        return OracleQueryColumnCmd(sqlQuery, tableNameSpace, this).execute()
    }
}
