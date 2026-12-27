// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core.result

import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.utils.LookupKey
import org.intellij.lang.annotations.Language
import kotlin.reflect.full.companionObject
import kotlin.reflect.full.declaredMemberProperties


/**
 * SQL语句类型
 */
enum class StatementType {
    DML,
    DDL,
    ALL
}
/**
 * 数据和 keys（用于删除、更新等判断，一般为主键）
 */
typealias TableRowListWithKeys = Pair<Collection<TableRow>, Collection<String>>
typealias TableRowWithKeys = Pair<TableRow, Collection<String>>

/**
 * (新索引，旧索引)
 */
typealias NewAndOldTableIndexPair = Pair<TableIndex, TableIndex>



/**
 * (新外键，旧外键)
 */
typealias NewAndOldTableForeignKeyPair = Pair<TableForeignKey, TableForeignKey>

/**
 * (新触发器，旧触发器)
 */
typealias NewAndOldTableTriggerPair = Pair<TableTrigger, TableTrigger>

/**
 * (新视图，旧视图)
 */
typealias NewAndOldDbViewPair = Pair<DbView, DbView>

/**
 * (新存储过程，旧存储过程)
 */
typealias NewAndOldProcedurePair = Pair<DbProcedure, DbProcedure>

/**
 * (新函数，旧函数)
 */
typealias NewAndOldDbFunctionPair = Pair<DbFunction, DbFunction>

/**
 * (新序列，旧序列)
 */
typealias NewAndOldDbSequencePair = Pair<DbSequence, DbSequence>

/**
 * sql语句类型
 * @param sqlKey 可配置相应sql生成的key
 * @param remark 后续作为备注生成在文件中的注释信息
 */
@Suppress("unused")
class SqlType<StreamParam> private constructor(val sqlKey: String, val remark: String, val statementType: StatementType) {


    companion object {


        // 清空表数据
        @JvmField
        val TRUNCATE = SqlType<Unit>("0000_truncate", "清空表数据", StatementType.DML)

        // 删除表数据
        @JvmField
        val DELETE = SqlType<LookupKey<TableRowWithKeys>>("0100_delete", "批量删除表数据", StatementType.DML)


        // 更新表数据
        @JvmField
        val UPDATE_ALL =
            SqlType<LookupKey<TableRowWithKeys>>("0200_update_all", "批量更新表数据(全量)", StatementType.DML)

        @JvmField
        val UPDATE_DIFF =
            SqlType<LookupKey<TableRowWithKeys>>("0210_update_diff", "批量更新表数据(差异)", StatementType.DML)


        // 插入表数据前缀（如 SQL Server 的 SET IDENTITY_INSERT ... ON）
        @JvmField
        val INSERT_PREFIX = SqlType<Unit>("0300_insert_prefix", "插入表数据前缀", StatementType.DML)



        @JvmField
        val INSERT = SqlType<LookupKey<TableRow>>("0310_insert", "插入表数据", StatementType.DML)


        // 插入表数据后缀（如 SQL Server 的 SET IDENTITY_INSERT ... OFF）
        @JvmField
        val INSERT_SUFFIX = SqlType<Unit>("0320_insert_suffix", "插入表数据后缀", StatementType.DML)


        // 自定义DML语句
        @JvmField
        val CUSTOM_DML =
            SqlType<LookupKey<String>>("0900_custom_dml", "自定义DML语句", StatementType.DML)




        // 创建表
        @JvmField
        val CREATE_TABLE = SqlType<LookupKey<Table>>("5000_create_table", "创建表", StatementType.DDL)


        // 修改表名
        @JvmField
        val MODIFY_TABLE_COMMENT = SqlType<LookupKey<String>>("5010_modify_table_comment", "修改表注释", StatementType.DDL)



        // 删除外键
        @JvmField
        val DROP_FOREIGN_KEY = SqlType<LookupKey<TableForeignKey>>("5100_drop_foregin_key", "删除外键", StatementType.DDL)


        // 删除外键
        @JvmField
        val MODIFY_FOREIGN_KEY = SqlType<LookupKey<NewAndOldTableForeignKeyPair>>("5110_modify_foregin_key", "修改外键", StatementType.DDL)




        // 添加外键
        @JvmField
        val ADD_FOREIGN_KEY = SqlType<LookupKey<TableForeignKey>>("5120_add_foregin_key", "添加外键", StatementType.DDL)





        // 删除索引
        @JvmField
        val DROP_INDEX = SqlType<LookupKey<TableIndex>>("5200_drop_index", "删除索引", StatementType.DDL)


        // 修改索引
        @JvmField
        val MODIFY_INDEX = SqlType<LookupKey<NewAndOldTableIndexPair>>("5210_modify_index", "修改索引", StatementType.DDL)


        // 创建索引
        @JvmField
        val ADD_INDEX = SqlType<LookupKey<TableIndex>>("5220_add_index", "创建索引", StatementType.DDL)



        // 删除列
        @JvmField
        val DROP_COLUMN = SqlType<LookupKey<TableColumn>>("5300_drop_column", "删除列", StatementType.DDL)

        // 修改列
        @JvmField
        val MODIFY_COLUMN = SqlType<LookupKey<TableColumn>>("5310_modify_column", "修改列", StatementType.DDL)


        // 添加列
        @JvmField
        val ADD_COLUMN = SqlType<LookupKey<TableColumn>>("5320_add_column", "增加列", StatementType.DDL)




        // ---------------- 触发器 ----------------
                @JvmField
        val DROP_TRIGGER = SqlType<LookupKey<TableTrigger>>("5400_drop_trigger", "删除触发器", StatementType.DDL)

                @JvmField
        val MODIFY_TRIGGER = SqlType<LookupKey<NewAndOldTableTriggerPair>>("5410_modify_trigger", "修改触发器", StatementType.DDL)

                @JvmField
        val ADD_TRIGGER = SqlType<LookupKey<TableTrigger>>("5420_add_trigger", "创建触发器", StatementType.DDL)


        // ---------------- 视图 ----------------
                @JvmField
        val DROP_VIEW = SqlType<LookupKey<DbView>>("5500_drop_view", "删除视图", StatementType.DDL)

                @JvmField
        val MODIFY_VIEW = SqlType<LookupKey<NewAndOldDbViewPair>>("5510_modify_view", "修改视图", StatementType.DDL)

                @JvmField
        val ADD_VIEW = SqlType<LookupKey<DbView>>("5520_add_view", "创建视图", StatementType.DDL)


        // ---------------- 存储过程 ----------------
                @JvmField
        val DROP_PROCEDURE = SqlType<LookupKey<DbProcedure>>("5600_drop_procedure", "删除存储过程", StatementType.DDL)

                @JvmField
        val MODIFY_PROCEDURE = SqlType<LookupKey<NewAndOldProcedurePair>>("5610_modify_procedure", "修改存储过程", StatementType.DDL)

                @JvmField
        val ADD_PROCEDURE = SqlType<LookupKey<DbProcedure>>("5620_add_procedure", "创建存储过程", StatementType.DDL)


        // ---------------- 函数 ----------------
                @JvmField
        val DROP_FUNCTION = SqlType<LookupKey<DbFunction>>("5700_drop_function", "删除函数", StatementType.DDL)

                @JvmField
        val MODIFY_FUNCTION = SqlType<LookupKey<NewAndOldDbFunctionPair>>("5710_modify_function", "修改函数", StatementType.DDL)

                @JvmField
        val ADD_FUNCTION = SqlType<LookupKey<DbFunction>>("5720_add_function", "创建函数", StatementType.DDL)


        // ---------------- 序列 ----------------
                @JvmField
        val DROP_SEQUENCE = SqlType<LookupKey<DbSequence>>("5800_drop_sequence", "删除序列", StatementType.DDL)

                @JvmField
        val MODIFY_SEQUENCE = SqlType<LookupKey<NewAndOldDbSequencePair>>("5810_modify_sequence", "修改序列", StatementType.DDL)

                @JvmField
        val ADD_SEQUENCE = SqlType<LookupKey<DbSequence>>("5820_add_sequence", "创建序列", StatementType.DDL)



        // 自定义DDL语句
        @JvmField
        val CUSTOM_DDL =
            SqlType<LookupKey<String>>("9900_custom_ddl", "自定义DDL语句", StatementType.DDL)




        /**
         * sqlKey -> 语句类型的映射
         *
         * 取自 [SqlType] 伴生对象中的全部常量，用于合并临时文件时判断
         * 每个 sqlKey 应归类到 DDL 还是 DML。
         */
         private val QUICK_LOOKUP_STATEMENT_TYPE_MAP: Map<String, SqlType<*>> by lazy {
            SqlType::class.companionObject!!.declaredMemberProperties
                .mapNotNull {
                    if(it.returnType.classifier == SqlType::class) {
                        val v = it.call(this)
                        if(v is SqlType<*>){
                            v.sqlKey to v
                        }else null
                    } else null
                }.toMap()
        }

        fun lookup(sqlType: String): SqlType<*> {
            return checkNotNull(QUICK_LOOKUP_STATEMENT_TYPE_MAP[sqlType]){
                "不支持的SQL类型：$sqlType"
            }
        }

        fun lookupIfNotExists(sqlType: String): SqlType<*>? {
            return QUICK_LOOKUP_STATEMENT_TYPE_MAP[sqlType]
        }
    }

    object InternalSqlTypes{
        // 删除表数据
        @JvmField
        val DELETE_GROUP =
            SqlType<LookupKey<TableRowListWithKeys>>(DELETE.sqlKey, "批量删除表数据（分组）", StatementType.DML)

        // 更新表数据
        @JvmField
        val UPDATE_ALL_GROUP =
            SqlType<LookupKey<TableRowListWithKeys>>(UPDATE_ALL.sqlKey, "批量更新表数据(全量)", StatementType.DML)

        @JvmField
        val UPDATE_DIFF_GROUP =
            SqlType<LookupKey<TableRowListWithKeys>>(UPDATE_DIFF.sqlKey, "批量更新表数据(差异)", StatementType.DML)


        // 批量插入表数据
        @JvmField
        val INSERT_GROUP = SqlType<LookupKey<Collection<TableRow>>>(INSERT.sqlKey, "插入表数据", StatementType.DML)


    }
}



@Suppress("UNCHECKED_CAST")
fun <T> SqlType<LookupKey<T>>.paramCast(params: Any?): T{
    return params as T
}

/**
 * sql语句结果
 * @param sqlType sql语句类型
 * @param sql 生成的sql语句
 */
class SqlResult(val sqlType: SqlType<*>, @field:Language("sql") val sql: String)
