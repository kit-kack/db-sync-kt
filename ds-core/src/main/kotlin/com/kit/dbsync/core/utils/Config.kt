// Created by kitkack on 2026/2/7.
package com.kit.dbsync.core.utils

import org.springframework.util.StringUtils

object DatasourceConfig {
    /**
     * 读取数据源配置项
     */
    fun readDataSourceProperties(
        key: String,
        required: Boolean,
        target: Map<String, Any>,
        base: Map<String, Any>
    ): String? {
        val result = (target[key] ?: base[key])?.toString()
        check(!required || StringUtils.hasText(result)) {
            "dataSource配置文件中缺少$key"
        }
        return result
    }
}