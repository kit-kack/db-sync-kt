package com.kit.dbsync.core.config.property

/**
 * 结构对比项，对应 generate.structure-diff-items 配置，多个项用英文逗号拼接（忽略大小写）
 *
 * 未配置时默认只对比 [BASIC] / [INDEX] / [FOREIGN_INDEX]；函数 / 存储过程 / 触发器 / 视图 / 序列
 * 需显式配置开启，其中整对象的删除语句另受 generate.structure-diff-drop 控制。
 *
 * ```yml
 * generate:
 *   structure-diff-items: basic,index,foreignIndex,function,procedure,trigger,view,sequence
 * ```
 */
enum class StructureDiffItem(val key: String, val remark: String) {

    /** 基本表结构：建表、表注释、字段 */
    BASIC("basic", "基本表结构"),

    /** 索引 */
    INDEX("index", "索引"),

    /** 外键 */
    FOREIGN_INDEX("foreignIndex", "外键"),

    /** 函数（schema 级对象，对比定义文本） */
    FUNCTION("function", "函数"),

    /** 存储过程（schema 级对象，对比定义文本） */
    PROCEDURE("procedure", "存储过程"),

    /** 触发器（随表对比，写入 @trigger 命名空间） */
    TRIGGER("trigger", "触发器"),

    /** 视图（schema 级对象，对比定义文本） */
    VIEW("view", "视图"),

    /** 序列（schema 级对象，对比重建的 CREATE SEQUENCE 文本；MySQL 无序列实现） */
    SEQUENCE("sequence", "序列");

    companion object {

        /** 未配置或留空时的默认对比项 */
        val DEFAULT: Set<StructureDiffItem> = setOf(BASIC, INDEX, FOREIGN_INDEX)

        /**
         * 解析 structure-diff-items 参数值，支持英文/中文逗号分隔、忽略大小写与首尾空白
         * 未配置或为空串时视为 [DEFAULT]
         */
        fun parse(value: String?): Set<StructureDiffItem> {
            val text = value?.trim().orEmpty()
            if (text.isEmpty()) {
                return DEFAULT
            }
            return text.split(',', '，')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { item ->
                    entries.firstOrNull { it.key.equals(item, ignoreCase = true) }
                        ?: error(
                            "structure-diff-items参数错误，只支持 ${entries.joinToString(" / ") { it.key }}，当前传入: $value"
                        )
                }
                .toSet()
        }

        /**
         * 读取 generate.structure-diff-items 配置
         */
        fun resolve(genConfig: ConfigMap): Set<StructureDiffItem> {
            return parse(GenerateProperty.STRUCTURE_DIFF_ITEMS.readValue(genConfig))
        }
    }
}
