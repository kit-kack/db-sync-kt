package com.kit.dbsync.core.config.property

import kotlin.reflect.KClass


class GenerateProperty<T : Any> private constructor(key: String, clazz: KClass<T>) :
    AbstractProperty<T>(key, clazz) {
    companion object {
        /**
         * 是否包含schema
         */
        val INCLUDE_SCHEMA = GenerateProperty("include-schema", Boolean::class)

        /**
         * SQL输出模式 : 'lowercase' | 'uppercase'
         */
        val SQL_OUTPUT_STYLE = GenerateProperty("sql-output-style", String::class)

        /**
         * 更新语句模式: 'update' | 'insert' | 'update-full'
         * update：更新差异字段
         * insert：转换为 delete+insert 语句
         * update-full：更新全部字段
         */
        val UPDATE_STATEMENT = GenerateProperty("update-statement", String::class)

        /**
         * 数据同步模式: 'diff' | 'full'
         */
        val TABLE_DATA_SYNC = GenerateProperty("table-data-sync", String::class)


        /**
         * 是否拆分数据和结构SQL文件
         */
        val SQL_FILE_SPLIT = GenerateProperty("sql-file-split", Boolean::class)


        /**
         * 差异对比时忽略的列
         */
        val DIFF_IGNORE_COLUMNS = GenerateProperty(
            "diff-ignore-columns",
            ConfigStrList::class
        )

        /**
         * 是否支持批量INSERT语句
         */
        val SUPPORT_BATCH_INSERT = GenerateProperty("support-batch-insert", Boolean::class)

        /**
         * 批量INSERT语句数量
         */
        val BATCH_INSERT_SIZE = GenerateProperty("batch-insert-size", Int::class)

        /**
         * 是否自动检测所有未禁用表的结构（包括data列表中未在structure中声明的表）
         */
        val STRUCTURE_AUTO_CHECK = GenerateProperty("structure-auto-check", Boolean::class)

        /**
         * 结构对比时字段名是否忽略大小写（索引字段、外键字段同样生效），默认 true
         */
        val COLUMN_NAME_IGNORE_CASE = GenerateProperty("column-name-ignore-case", Boolean::class)

        /**
         * 结构对比项，多个用英文逗号拼接:
         * 'basic' | 'index' | 'foreignIndex' | 'function' | 'procedure' | 'trigger' | 'view' | 'sequence'
         * basic：基本表结构（建表、表注释、字段）；index：索引；foreignIndex：外键；
         * function：函数、procedure：存储过程、trigger：触发器、view：视图、sequence：序列（后五项为预留：已有元数据查询，暂未接入对比与 SQL 生成）
         * 未配置时默认全部对比，见 [StructureDiffItem]
         */
        val STRUCTURE_DIFF_ITEMS = GenerateProperty("structure-diff-items", String::class)

        /**
         * 是否生成整对象删除语句（视图 / 函数 / 存储过程 / 触发器 / 序列 的 DROP），默认 false；
         * 不影响表内的删列、删索引、删外键语句，也不涉及删表（无 DROP TABLE）
         */
        val STRUCTURE_DIFF_DROP = GenerateProperty("structure-diff-drop", Boolean::class)
    }


}