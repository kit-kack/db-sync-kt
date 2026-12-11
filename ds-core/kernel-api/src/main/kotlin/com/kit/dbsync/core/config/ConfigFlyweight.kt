// Created by kitkack on 2025/7/5.
package com.kit.dbsync.core.config

import com.kit.dbsync.core.config.property.ConfigMap
import com.kit.dbsync.core.config.property.StructureDiffItem
import com.kit.dbsync.core.event.DbEvent
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlOutputStyle
import com.kit.dbsync.core.utils.AttrHolder
import com.kit.dbsync.core.utils.EnvHolder
import org.springframework.expression.ExpressionParser
import java.util.concurrent.Executor


/**
 * 配置共享类
 */
interface ConfigFlyweight {

    val profile: String
    val config: ConfigMap
    val expressionParser: ExpressionParser
    val executor: Executor

    val attrs: AttrHolder<ConfigFlyweight>

    // =========================== helper ================================
    val datasourceHolder: EnvHolder<DatasourceHolder>
    val sqlTemplate: SqlTemplate


    // =========================== direct property access ================================
    val genConfig: ConfigMap
    val metaConfig: ConfigMap
    val globalLowerIgnoreDiffColumns: Set<String>
    val sqlOutputStyle: SqlOutputStyle

    /**
     * 结构对比时字段名是否忽略大小写（索引字段、外键字段同样生效）
     */
    val columnNameIgnoreCase: Boolean

    /**
     * 结构对比项（generate.structure-diff-items），未配置时为 basic / index / foreignIndex
     */
    val structureDiffItems: Set<StructureDiffItem>

    /**
     * 是否生成整对象删除语句（generate.structure-diff-drop），默认 false
     */
    val structureDiffDrop: Boolean


    // =========================== event ================================
    /**
     * 触发事件
     */
    fun triggerEvent(event: DbEvent)


    // =========================== sqlGenerator ================================
    /**
     * 这里使用测试环境的生成语法
     */
    fun createSqlGenerator(lowercaseTableName: String): SqlGenerator
}
