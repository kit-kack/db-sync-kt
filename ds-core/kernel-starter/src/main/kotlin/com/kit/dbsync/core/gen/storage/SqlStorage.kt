// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.diff.DiffRecorder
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

    internal fun doInitOnce(diffRecorder: DiffRecorder? = null) {
        if (!this.isInitTriggered) {
            synchronized(this) {
                if (!this.isInitTriggered) {
                    this.isInitTriggered = true
                    this.init(diffRecorder)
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
     * @param diffRecorder 当前运行的全局差异采集器，未启用时为 null；
     * 具体存储实现可自行决定如何处理差异采集与报告输出。
     */
    @JvmOverloads
    open fun init(diffRecorder: DiffRecorder? = null) {}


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
