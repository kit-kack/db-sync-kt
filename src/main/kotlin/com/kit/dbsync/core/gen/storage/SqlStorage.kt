// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.gen.result.SqlResult
import com.kit.dbsync.core.gen.result.StatementType

/**
 * 计算最终的场景
 */
internal fun computedFinalScene(scene: String? = null, statementType: StatementType? = null): String{
    val finalScene = scene ?: "common"
    return if(statementType != null){ "$finalScene-${statementType.name}" } else { finalScene }
}

/**
 * sql存储接口
 */
interface SqlStorage {

    /**
     * 初始化方法
     */
    fun init(){}


    /**
     * 结束方法
     */
    fun close()

    /**
     * 写入sql结果
     */
    fun writeSqlResult(tableName: String, sqlList: List<SqlResult>, scene: String? = null)


    /**
     * 写入原始文本
     */
    fun writeRaw(content: String, scene: String? = null, statementType: StatementType? = null)


    /**
     * 获取最终内容
     */
    fun getFinalContent(scene: String? = null, statementType: StatementType? = null): String?


}