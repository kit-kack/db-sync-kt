package com.kit.dbsync.core.dialect.postgresql

import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQueryColumnCmd
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQueryForeignKeyCmd
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQueryFunctionCmd
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQuerySequenceCmd
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQueryViewCmd
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQueryIndexCmd
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQueryProcedureCmd
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQueryTriggerCmd
import com.kit.dbsync.core.dialect.postgresql.cmd.PgQueryTableCmd
import com.kit.dbsync.core.dialect.postgresql.sql.*
import com.kit.dbsync.core.dialect.postgresql.utils.PgRoutineDdl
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


@Suppress("SqlDialectInspection")
open class PostgresqlDialect : Dialect {
    /**
     * SQL关键字转义符号
     */
    override val keywordQuote = '"' to '"'

    /**
     * Druid数据库类型
     */
    override val dbType = DbType.postgresql

    override val supportedIndexAttrs: List<Lookup<TableIndex, *>> = listOf(
        TableIndex.COMMON_HAS_EXPRESSION,
        TableIndex.COMMON_FILTER_CONDITION,
        TableIndex.PG_WITH_PARAMS,
        TableIndex.PG_HAS_OPS,
    )

    /**
     * 保存到本地文件内容时处理转义字符
     */
    override fun translateEscapeCharsWhenStorage(value: Any, columnType: TableColumnType, context: GenContext): String {
        if (value is Number) {
            return value.toString()
        }
        if (value is Boolean) {
            return context.style(if (value) "true" else "false")
        }
        if (value is ByteArray) {
            if (value.isEmpty()) {
                return "''"
            }
            return "'\\x${value.toHexStringFast(context.sqlOutputStyle)}'"
        }

        val valueStr = value.toString()
        val isNeedEPrefix = valueStr.contains("[\r\n]".toRegex())
        val str = valueStr.replace(
            "[\r\n'\\\\]".toRegex()
        ) {
            when (it.value) {
                "\r" -> "\\r"
                "\n" -> "\\n"
                "\\" -> if (isNeedEPrefix) "\\\\" else "\\"
                "'" -> "''"
                else -> it.value
            }
        }

        if (isNeedEPrefix) {
            return "${context.style("e")}'${str}'"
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
            SqlType.ADD_COLUMN -> PgColumnAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_COLUMN -> PgColumnModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_INDEX -> PgIndexCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_INDEX -> {
                val (newIndex,oldIndex) = params.getChangedItem(sqlType)
                PgIndexCreateSqlBuilder(sqlGenerator, newIndex)
                    .apply {
                        prefixBuilder = PgIndexDropSqlBuilder(sqlGenerator, oldIndex)
                    }
            }
            SqlType.DROP_INDEX -> PgIndexDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.ADD_FOREIGN_KEY -> PgForeignKeyAddSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.DROP_FOREIGN_KEY -> PgForeignKeyDropSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.MODIFY_FOREIGN_KEY -> {
                val (newForeignKey,oldForeignKey) = params.getChangedItem(sqlType)
                PgForeignKeyAddSqlBuilder(sqlGenerator, newForeignKey)
                    .apply {
                        prefixBuilder = PgForeignKeyDropSqlBuilder(sqlGenerator, oldForeignKey)
                    }
            }
            SqlType.MODIFY_TABLE_COMMENT -> PgTableCommentModifySqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            SqlType.CREATE_TABLE -> PgTableCreateSqlBuilder(sqlGenerator, params.getChangedItem(sqlType))
            // ---- 例程 / 视图 / 触发器 / 序列 ----
            SqlType.ADD_FUNCTION -> PgRoutineDdl.createFunction(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_FUNCTION -> PgRoutineDdl.dropFunction(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_FUNCTION -> {
                val (newFn, oldFn) = params.getChangedItem<NewAndOldDbFunctionPair>(sqlType)
                PgRoutineDdl.modifyFunction(newFn, oldFn, sqlGenerator)
            }
            SqlType.ADD_PROCEDURE -> PgRoutineDdl.createProcedure(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_PROCEDURE -> PgRoutineDdl.dropProcedure(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_PROCEDURE -> {
                val (newP, oldP) = params.getChangedItem<NewAndOldProcedurePair>(sqlType)
                PgRoutineDdl.modifyProcedure(newP, oldP, sqlGenerator)
            }
            SqlType.ADD_VIEW -> PgRoutineDdl.createView(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_VIEW -> PgRoutineDdl.dropView(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_VIEW -> {
                val (newV, oldV) = params.getChangedItem<NewAndOldDbViewPair>(sqlType)
                PgRoutineDdl.modifyView(newV, oldV, sqlGenerator)
            }
            SqlType.ADD_TRIGGER -> PgRoutineDdl.createTrigger(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_TRIGGER -> PgRoutineDdl.dropTrigger(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_TRIGGER -> {
                val (newT, oldT) = params.getChangedItem<NewAndOldTableTriggerPair>(sqlType)
                PgRoutineDdl.modifyTrigger(newT, oldT, sqlGenerator)
            }
            SqlType.ADD_SEQUENCE -> PgRoutineDdl.createSequence(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.DROP_SEQUENCE -> PgRoutineDdl.dropSequence(params.getChangedItem(sqlType), sqlGenerator)
            SqlType.MODIFY_SEQUENCE -> {
                val (newS, oldS) = params.getChangedItem<NewAndOldDbSequencePair>(sqlType)
                PgRoutineDdl.modifySequence(newS, oldS, sqlGenerator)
            }
            else -> return super.genSql(sqlType, sqlGenerator, params)
        }.let { Some(it) }
    }

    /**
     * 查询表及其注释
     */
    override fun queryTables(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<LiteTable> {
        return PgQueryTableCmd(sqlQuery, tableNameSpace).execute()
    }

    /**
     * 查询索引
     */
    override fun queryIndex(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace,
    ): List<TableIndex> {
        return PgQueryIndexCmd(sqlQuery, tableNameSpace, this).execute()
    }


    /**
     * 查询外键
     */
    override fun queryForeignKeys(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableForeignKey> {
        return PgQueryForeignKeyCmd(sqlQuery, tableNameSpace).execute()
    }


    /**
     * 查询存储过程
     */
    override fun queryProcedures(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbProcedure> {
        return PgQueryProcedureCmd(sqlQuery, tableNameSpace).execute()
    }

    /**
     * 查询触发器
     */
    override fun queryTriggers(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableTrigger> {
        return PgQueryTriggerCmd(sqlQuery, tableNameSpace).execute()
    }
    /**
     * 查询函数
     */
    override fun queryFunctions(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbFunction> {
        return PgQueryFunctionCmd(sqlQuery, tableNameSpace).execute()
    }
    /**
     * 查询视图
     */
    override fun queryViews(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbView> {
        return PgQueryViewCmd(sqlQuery, tableNameSpace).execute()
    }
    /**
     * 查询序列
     */
    override fun querySequences(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<DbSequence> {
        return PgQuerySequenceCmd(sqlQuery, tableNameSpace).execute()
    }




    /**
     * 查询表字段
     */
    override fun queryColumns(
        sqlQuery: SqlQuery,
        tableNameSpace: TableNameSpace
    ): List<TableColumn> {
        return PgQueryColumnCmd(sqlQuery, tableNameSpace, this).execute()
    }
}
