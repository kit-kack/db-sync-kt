package com.kit.dbsync.core.dialect.sqlserver

import com.alibaba.druid.DbType
import com.kit.dbsync.core.action.SqlChannelCallback
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.sqlserver.cmd.*
import com.kit.dbsync.core.dialect.sqlserver.callback.InsertSectionSqlChannelCallback
import com.kit.dbsync.core.dialect.sqlserver.sql.*
import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerRoutineDdl
import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.NewAndOldDbFunctionPair
import com.kit.dbsync.core.result.NewAndOldDbSequencePair
import com.kit.dbsync.core.result.NewAndOldDbViewPair
import com.kit.dbsync.core.result.NewAndOldProcedurePair
import com.kit.dbsync.core.result.NewAndOldTableIndexPair
import com.kit.dbsync.core.result.NewAndOldTableTriggerPair
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.builder.RawSqlBuilder
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.result.support.GenContext
import com.kit.dbsync.core.result.support.GenParams
import com.kit.dbsync.core.utils.Lookup
import com.kit.dbsync.core.utils.None
import com.kit.dbsync.core.utils.Option
import com.kit.dbsync.core.utils.Some
import com.kit.dbsync.core.utils.toHexStringFast
import java.sql.Time
import java.sql.Timestamp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date

/**
 * SQL Server 方言实现。
 *
 * 语法参考 Microsoft SQL Server Transact-SQL 官方文档：
 * - 标识符使用方括号 [name]，数据类型使用 sys.types 中的系统类型名
 * - 自增列使用 IDENTITY(1,1)
 * - 表/列注释通过 MS_Description 扩展属性维护
 */
@Suppress("SqlDialectInspection")
open class SqlServerDialect : Dialect {
    /**
     * SQL关键字转义符号
     */
    override val keywordQuote = '[' to ']'

    /**
     * Druid数据库类型
     */
    override val dbType = DbType.sqlserver

    override val supportedIndexAttrs: List<Lookup<TableIndex, *>> = listOf(
        TableIndex.COMMON_FILTER_CONDITION,
        TableIndex.SQLSERVER_IS_CLUSTERED,
        TableIndex.SQLSERVER_IS_UNIQUE_CONSTRAINT,
        TableIndex.SQLSERVER_INCLUDED_COLUMNS,
    )

    /**
     * 保存到本地文件内容时处理转义字符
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
                return "0x"
            }
            return "0x" + value.toHexStringFast(context.sqlOutputStyle)
        }
        formatTemporalLiteral(value, columnType)?.let {
            return it
        }
        // 字符串统一使用 N'...'，避免目标列为 nvarchar 时非 ASCII 字符因代码页丢失
        return "N'" + value.toString().replace("'", "''") + "'"
    }

    private fun formatTemporalLiteral(value: Any, columnType: TableColumnType): String? {
        val typeName = columnType.name.lowercase()
        val scale = columnType.scale.coerceIn(0, 7)

        val localDateTime: LocalDateTime? = when (value) {
            is Timestamp -> value.toLocalDateTime()
            is java.sql.Date -> value.toLocalDate().atStartOfDay()
            is Time -> value.toLocalTime().atDate(LocalDate.of(1970, 1, 1))
            is Date -> LocalDateTime.ofInstant(value.toInstant(), ZoneId.systemDefault())
            is LocalDateTime -> value
            is OffsetDateTime -> value.toLocalDateTime()
            is ZonedDateTime -> value.toLocalDateTime()
            else -> null
        }
        val localDate: LocalDate? = when (value) {
            is java.sql.Date -> value.toLocalDate()
            is LocalDate -> value
            is LocalDateTime -> value.toLocalDate()
            is OffsetDateTime -> value.toLocalDate()
            is ZonedDateTime -> value.toLocalDate()
            else -> null
        }
        val localTime: LocalTime? = when (value) {
            is Time -> value.toLocalTime()
            is LocalTime -> value
            is LocalDateTime -> value.toLocalTime()
            is OffsetDateTime -> value.toLocalTime()
            is ZonedDateTime -> value.toLocalTime()
            else -> null
        }
        if (localDateTime == null && localDate == null && localTime == null) {
            return null
        }

        return when {
            typeName == "date" -> {
                val date = localDate ?: localDateTime!!.toLocalDate()
                // Oracle 的 DATE 带时分秒，来源值含非零时间时保留时间部分
                val hasTimePart = value !is java.sql.Date &&
                        localTime != null && localTime != LocalTime.MIDNIGHT
                if (hasTimePart) {
                    "'" + formatDateTime(localDateTime!!, 0) + "'"
                } else {
                    "'" + date.format(DateTimeFormatter.ISO_LOCAL_DATE) + "'"
                }
            }

            typeName == "time" -> {
                val time = localTime ?: localDateTime!!.toLocalTime()
                "'" + formatTime(time, scale) + "'"
            }

            typeName == "datetimeoffset" && value is OffsetDateTime -> {
                val offset = DateTimeFormatter.ofPattern("xxx").format(value.offset)
                "'" + formatDateTime(value.toLocalDateTime(), scale) + " " + offset + "'"
            }

            else -> {
                val dateTime = localDateTime
                    ?: localDate?.atStartOfDay()
                    ?: LocalDateTime.of(LocalDate.of(1970, 1, 1), localTime!!)
                "'" + formatDateTime(dateTime, scale) + "'"
            }
        }
    }

    private fun formatDateTime(dateTime: LocalDateTime, scale: Int): String {
        val pattern = DATE_TIME_PATTERN + if (scale > 0) "." + "S".repeat(scale) else ""
        return dateTime.format(DateTimeFormatter.ofPattern(pattern))
    }

    private fun formatTime(time: LocalTime, scale: Int): String {
        val pattern = TIME_PATTERN + if (scale > 0) "." + "S".repeat(scale) else ""
        return time.format(DateTimeFormatter.ofPattern(pattern))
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
            SqlType.ADD_COLUMN -> Some(SqlServerColumnAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
            SqlType.MODIFY_COLUMN -> Some(SqlServerColumnModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
            SqlType.ADD_INDEX -> Some(SqlServerIndexCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
            SqlType.MODIFY_INDEX -> {
                val (newIndex, oldIndex) = params.getChangedItem<NewAndOldTableIndexPair>(sqlType)
                Some(
                    SqlServerIndexCreateSqlBuilder(sqlGenerator, newIndex).apply {
                        prefixBuilder = SqlServerIndexDropSqlBuilder(sqlGenerator, oldIndex)
                    }
                )
            }
            SqlType.DROP_INDEX -> Some(SqlServerIndexDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
            SqlType.ADD_FOREIGN_KEY -> Some(SqlServerForeignKeyAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
            SqlType.DROP_FOREIGN_KEY -> Some(SqlServerForeignKeyDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
            SqlType.MODIFY_FOREIGN_KEY -> {
                val (newForeignKey, oldForeignKey) = params.getChangedItem(sqlType)
                Some(
                    SqlServerForeignKeyAddSqlBuilder(sqlGenerator, newForeignKey).apply {
                        prefixBuilder = SqlServerForeignKeyDropSqlBuilder(sqlGenerator, oldForeignKey)
                    }
                )
            }
            SqlType.MODIFY_TABLE_COMMENT -> Some(
                SqlServerTableCommentModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            )
            SqlType.CREATE_TABLE -> Some(SqlServerTableCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType)))
            // ---- 例程 / 视图 / 触发器 / 序列 ----
            SqlType.ADD_FUNCTION -> Some(SqlServerRoutineDdl.createFunction(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.DROP_FUNCTION -> Some(SqlServerRoutineDdl.dropFunction(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.MODIFY_FUNCTION -> {
                val (newFn, oldFn) = params.getChangedItem<NewAndOldDbFunctionPair>(sqlType)
                Some(SqlServerRoutineDdl.modifyFunction(newFn, oldFn, sqlGenerator))
            }
            SqlType.ADD_PROCEDURE -> Some(SqlServerRoutineDdl.createProcedure(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.DROP_PROCEDURE -> Some(SqlServerRoutineDdl.dropProcedure(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.MODIFY_PROCEDURE -> {
                val (newP, oldP) = params.getChangedItem<NewAndOldProcedurePair>(sqlType)
                Some(SqlServerRoutineDdl.modifyProcedure(newP, oldP, sqlGenerator))
            }
            SqlType.ADD_VIEW -> Some(SqlServerRoutineDdl.createView(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.DROP_VIEW -> Some(SqlServerRoutineDdl.dropView(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.MODIFY_VIEW -> {
                val (newV, oldV) = params.getChangedItem<NewAndOldDbViewPair>(sqlType)
                Some(SqlServerRoutineDdl.modifyView(newV, oldV, sqlGenerator))
            }
            SqlType.ADD_TRIGGER -> Some(SqlServerRoutineDdl.createTrigger(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.DROP_TRIGGER -> Some(SqlServerRoutineDdl.dropTrigger(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.MODIFY_TRIGGER -> {
                val (newT, oldT) = params.getChangedItem<NewAndOldTableTriggerPair>(sqlType)
                Some(SqlServerRoutineDdl.modifyTrigger(newT, oldT, sqlGenerator))
            }
            SqlType.ADD_SEQUENCE -> Some(SqlServerRoutineDdl.createSequence(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.DROP_SEQUENCE -> Some(SqlServerRoutineDdl.dropSequence(params.getChangedItem(sqlType), sqlGenerator))
            SqlType.MODIFY_SEQUENCE -> {
                val (newS, oldS) = params.getChangedItem<NewAndOldDbSequencePair>(sqlType)
                Some(SqlServerRoutineDdl.modifySequence(newS, oldS, sqlGenerator))
            }
            // 按表 INSERT 段落前缀/后缀：含自增列时输出一次 IDENTITY_INSERT 开关
            SqlType.INSERT_PREFIX -> identityInsertSql(sqlGenerator, "on")
                ?.let { Some(RawSqlBuilder(it, sqlGenerator)) } ?: None
            SqlType.INSERT_SUFFIX -> identityInsertSql(sqlGenerator, "off")
                ?.let { Some(RawSqlBuilder(it, sqlGenerator)) } ?: None
            else -> super.genSql(sqlType, sqlGenerator, params)
        }
    }

    /**
     * 表含 IDENTITY 列时生成 SET IDENTITY_INSERT ... ON/OFF，否则返回 null。
     */
    private fun identityInsertSql(sqlGenerator: SqlGenerator, state: String): String? {
        if (sqlGenerator.table.columnList.none { it.isAutoIncrement }) {
            return null
        }
        return "${sqlGenerator.style("set identity_insert")} ${sqlGenerator.transformedTableName} ${sqlGenerator.style(state)};"
    }

    /**
     * 含自增列的表需要 IDENTITY_INSERT 开关回调；不含自增列的表不追加。
     */
    override fun sqlChannelCallbacks(sqlGenerator: SqlGenerator): List<SqlChannelCallback> {
        if (sqlGenerator.table.columnList.none { it.isAutoIncrement }) {
            return emptyList()
        }
        return listOf(InsertSectionSqlChannelCallback())
    }

    override fun queryTables(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<LiteTable> {
        return SqlServerQueryTableCmd(sqlQuery, tableNameSpace).execute()
    }

    override fun queryColumns(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableColumn> {
        return SqlServerQueryColumnCmd(sqlQuery, tableNameSpace, this).execute()
    }

    override fun queryIndex(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableIndex> {
        return SqlServerQueryIndexCmd(sqlQuery, tableNameSpace, this).execute()
    }

    override fun queryForeignKeys(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableForeignKey> {
        return SqlServerQueryForeignKeyCmd(sqlQuery, tableNameSpace).execute()
    }

    override fun queryProcedures(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<DbProcedure> {
        return SqlServerQueryProcedureCmd(sqlQuery, tableNameSpace).execute()
    }

    override fun queryTriggers(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableTrigger> {
        return SqlServerQueryTriggerCmd(sqlQuery, tableNameSpace).execute()
    }

    override fun queryFunctions(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<DbFunction> {
        return SqlServerQueryFunctionCmd(sqlQuery, tableNameSpace).execute()
    }

    override fun queryViews(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<DbView> {
        return SqlServerQueryViewCmd(sqlQuery, tableNameSpace).execute()
    }

    override fun querySequences(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<DbSequence> {
        return SqlServerQuerySequenceCmd(sqlQuery, tableNameSpace).execute()
    }

    companion object {
        private const val DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss"
        private const val TIME_PATTERN = "HH:mm:ss"
    }
}
