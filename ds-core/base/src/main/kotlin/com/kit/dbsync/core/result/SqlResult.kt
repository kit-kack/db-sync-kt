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
    DDL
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
 * sql语句类型
 * @param sqlKey 可配置相应sql生成的key
 * @param remark 后续作为备注生成在文件中的注释信息
 */
@Suppress("unused")
class SqlType<StreamParam> private constructor(val sqlKey: String, val remark: String, val statementType: StatementType) {


    companion object {
        @JvmField
        val INSERT_WITH_DELETE = SqlType<LookupKey<TableRowWithKeys>>("insert_with_delete", "插入表数据", StatementType.DML)

        @JvmField
        val INSERT = SqlType<LookupKey<TableRow>>("insert", "插入表数据", StatementType.DML)


//        @JvmField
//        val INSERT_LIST = SqlType<LookupKey<Iterator<TableRow>>>("insert", "插入表数据", StatementType.DML)

        // 更新表数据
        @JvmField
        val UPDATE_ALL =
            SqlType<LookupKey<TableRowWithKeys>>("updateAll", "批量更新表数据(全量)", StatementType.DML)

        @JvmField
        val UPDATE_DIFF =
            SqlType<LookupKey<TableRowWithKeys>>("updateDiff", "批量更新表数据(差异)", StatementType.DML)

        // 删除表数据
        @JvmField
        val DELETE = SqlType<LookupKey<TableRowWithKeys>>("delete", "批量删除表数据", StatementType.DML)

        // 删除表数据（分组）
        @JvmField
        val DELETE_GROUP =
            SqlType<LookupKey<TableRowListWithKeys>>("deleteGroup", "批量删除表数据（分组）", StatementType.DML)

        // 清空表数据
        @JvmField
        val TRUNCATE = SqlType<Unit>("truncateSql", "清空表数据", StatementType.DML)

        // 修改表名
        @JvmField
        val MODIFY_TABLE_COMMENT = SqlType<LookupKey<String>>("modifyTableCommentSql", "修改表注释", StatementType.DDL)

        // 创建表
        @JvmField
        val CREATE_TABLE = SqlType<LookupKey<Table>>("createTableSql", "创建表", StatementType.DDL)

        // 添加列
        @JvmField
        val ADD_COLUMN = SqlType<LookupKey<TableColumn>>("addColumnSql", "增加列", StatementType.DDL)

        // 修改列
        @JvmField
        val MODIFY_COLUMN = SqlType<LookupKey<TableColumn>>("modifyColumnSql", "修改列", StatementType.DDL)

        // 删除列
        @JvmField
        val DROP_COLUMN = SqlType<LookupKey<TableColumn>>("dropColumnSql", "删除列", StatementType.DDL)

        // 删除索引
        @JvmField
        val DROP_INDEX = SqlType<LookupKey<TableIndex>>("dropIndexSql", "删除索引", StatementType.DDL)

        // 创建索引
        @JvmField
        val ADD_INDEX = SqlType<LookupKey<TableIndex>>("createIndexSql", "创建索引", StatementType.DDL)

        // 修改索引
        @JvmField
        val MODIFY_INDEX = SqlType<LookupKey<NewAndOldTableIndexPair>>("modifyIndexSql", "修改索引", StatementType.DDL)

        // 添加外键
        @JvmField
        val ADD_FOREIGN_KEY = SqlType<LookupKey<TableForeignKey>>("addForeignKeySql", "添加外键", StatementType.DDL)

        // 删除外键
        @JvmField
        val DROP_FOREIGN_KEY = SqlType<LookupKey<TableForeignKey>>("dropForeignKeySql", "删除外键", StatementType.DDL)

        // 删除外键
        @JvmField
        val MODIFY_FOREIGN_KEY = SqlType<LookupKey<NewAndOldTableForeignKeyPair>>("modifyForeignKeySql", "修改外键", StatementType.DDL)


        // 自定义DDL语句
        @JvmField
        val CUSTOM_DDL =
            SqlType<LookupKey<String>>("customDdl", "自定义DDL语句", StatementType.DDL)


        // 自定义DML语句
        @JvmField
        val CUSTOM_DML =
            SqlType<LookupKey<String>>("customDml", "自定义DML语句", StatementType.DML)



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