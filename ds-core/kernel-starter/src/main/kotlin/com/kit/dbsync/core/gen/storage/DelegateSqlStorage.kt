// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.storage


import com.kit.dbsync.core.diff.DiffRecorder
import com.kit.dbsync.core.result.StatementType
import java.util.*

class DelegateSqlStorage(
    private val sqlStorageList: List<SqlStorage>
) : SqlStorage() {

    /**
     * 初始化方法
     */
    override fun init(diffRecorder: DiffRecorder?) {
        sqlStorageList.forEach {
            it.doInitOnce(diffRecorder)
        }
    }
    /**
     * 结束方法
     */
    override fun close() {
        sqlStorageList.forEach {
            it.doCloseOnce()
        }
    }


    /**
     * 获取最终内容
     */
    override fun getMergedContent(statementType: StatementType): String {
        val mergedContentJoiner  = StringJoiner("\n")
        sqlStorageList.forEach {
            it.getMergedContent(statementType)?.apply {
                mergedContentJoiner.add(this)
            }
        }
        return mergedContentJoiner.toString()
    }
}
