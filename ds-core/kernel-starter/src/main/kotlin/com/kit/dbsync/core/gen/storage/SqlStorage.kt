// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.StatementType


/**
 * sql存储接口
 */
abstract class SqlStorage {
    @Volatile
    private var isInitTriggered = false

    @Volatile
    private var isCloseTriggered = false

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

    protected fun checkNotClosed(){
        if(isCloseTriggered){
            error("SqlStorage is already closed")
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
     * 写入原始文本
     */
    open fun writeRawSql(sqlResult: SqlResult, namespace: String? = null) {}

    /**
     * 获取最终内容
     */
    abstract fun getMergedContent(statementType: StatementType = StatementType.ALL): String?

}