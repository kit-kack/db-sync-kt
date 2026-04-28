// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.StatementType


/**
 * sql存储接口
 */
abstract class SqlStorage {
    @Volatile
    internal var isInitTriggered = false

    @Volatile
    internal var isCloseTriggered = false

    internal fun doInitOnce() {
        if (!this.isInitTriggered) {
            synchronized(this) {
                if (!this.isInitTriggered) {
                    this.isInitTriggered = true
                    this.init()
                }
            }
        }
    }

    internal fun doCloseOnce() {
        if (!this.isCloseTriggered) {
            synchronized(this) {
                if (!this.isCloseTriggered) {
                    this.isCloseTriggered = false
                    this.close()
                }
            }
        }
    }


    /**
     * 初始化方法
     */
    open fun init() {}


    /**
     * 结束方法
     */
    abstract fun close()

    /**
     * 写入sql结果
     */
    abstract fun writeSqlResult(tableName: String, sqlList: List<SqlResult>, scene: String? = null)


    /**
     * 写入原始文本
     */
    abstract fun writeRaw(content: String, scene: String? = null, statementType: StatementType? = null)


    /**
     * 获取最终内容
     */
    abstract fun getFinalContent(scene: String? = null, statementType: StatementType? = null): String?


}