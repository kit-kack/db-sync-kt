// Created by kitkack on 2026/7/19.
package com.kit.dbsync.core.config.property

import kotlin.reflect.KClass

class MetaProperty<T : Any> private constructor(key: String, clazz: KClass<T>) :
    AbstractProperty<T>(key, clazz) {
    companion object {
        /**
         * 生成文件数量限制
         */
        val FILE_LIMIT = MetaProperty("file-limit", String::class)

        /**
         * 文件生成开头内容
         */
        val FILE_START_CONTENT = MetaProperty("file-start-content", String::class)

        /**
         * 可视化 diff 报告是否启用，默认 true
         */
        val VISUAL_DIFF_SUPPORT = MetaProperty("visual-diff-support", Boolean::class)

        /**
         * 数据 diff 每个维度（新增 / 删除 / 更新）最多展示的明细条数，默认 10
         */
        val VISUAL_DIFF_DATA_COUNT_LIMIT = MetaProperty("visual-diff-data-count-limit", Int::class)

        const val DEFAULT_VISUAL_DIFF_DATA_COUNT_LIMIT = 10

        /**
         * 读取 meta.visual-diff-support，未配置时默认启用
         */
        fun resolveVisualDiffSupport(metaConfig: ConfigMap): Boolean {
            return VISUAL_DIFF_SUPPORT.readBoolValue(metaConfig, defaultValue = true)
        }

        /**
         * 读取 meta.visual-diff-data-count-limit：
         * 未配置或非法值回退默认 10；0 表示只展示数量、不展示明细行；负数视为非法值回退默认
         */
        fun resolveVisualDiffDataCountLimit(metaConfig: ConfigMap): Int {
            val raw = metaConfig[VISUAL_DIFF_DATA_COUNT_LIMIT.key] ?: return DEFAULT_VISUAL_DIFF_DATA_COUNT_LIMIT
            val parsed = when (raw) {
                is Number -> raw.toInt()
                is String -> raw.trim().toIntOrNull()
                else -> null
            }
            return if (parsed != null && parsed >= 0) parsed else DEFAULT_VISUAL_DIFF_DATA_COUNT_LIMIT
        }
    }
}
