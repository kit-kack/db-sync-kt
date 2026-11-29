package com.kit.dbsync.core.config.property

/**
 * 结构对比项，对应 generate.structure-diff-items 配置，多个项用英文逗号拼接（忽略大小写）
 *
 * 目前有对比实现的只有 [BASIC] / [INDEX] / [FOREIGN_INDEX]；
 * [FUNCTION] / [PROCEDURE] / [TRIGGER] / [VIEW] / [SEQUENCE] 为预留项，引擎尚未实现对应对象的元数据读取与对比，配置后不产生 SQL。
 *
 * ```yml
 * generate:
 *   structure-diff-items: basic,index,foreignIndex
 * ```
 */
enum class StructureDiffItem(val key: String, val remark: String) {

    /** 基本表结构：建表、表注释、字段 */
    BASIC("basic", "基本表结构"),

    /** 索引 */
    INDEX("index", "索引"),

    /** 外键 */
    FOREIGN_INDEX("foreignIndex", "外键"),

    /** 函数（预留项：当前引擎尚无函数对比实现，配置后不产生 SQL） */
    FUNCTION("function", "函数"),

    /** 存储过程（预留项：当前引擎尚无存储过程对比实现，配置后不产生 SQL） */
    PROCEDURE("procedure", "存储过程"),

    /** 触发器（预留项：当前引擎尚无触发器对比实现，配置后不产生 SQL） */
    TRIGGER("trigger", "触发器"),

    /** 视图（预留项：当前引擎尚无视图对比实现，配置后不产生 SQL） */
    VIEW("view", "视图"),

    /** 序列（预留项：当前引擎尚无序列对比实现，配置后不产生 SQL） */
    SEQUENCE("sequence", "序列");

    companion object {

        /** 默认（未配置或留空）对比全部项 */
        private val ALL: Set<StructureDiffItem> = entries.toSet()

        /**
         * 解析 structure-diff-items 参数值，支持英文/中文逗号分隔、忽略大小写与首尾空白
         * 未配置或为空串时视为全部对比
         */
        fun parse(value: String?): Set<StructureDiffItem> {
            val text = value?.trim().orEmpty()
            if (text.isEmpty()) {
                return ALL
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
