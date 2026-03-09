// Created by kitkack on 2025/11/23.
package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.gen.result.SqlResult
import com.kit.dbsync.core.gen.result.StatementType

class DelegateSqlStorage(
    private val sqlStorageList: List<SqlStorage>
) : SqlStorage() {
    /**
     * 结束方法
     */
    override fun close() {
        sqlStorageList.forEach {
            if (!it.isCloseTriggered) {
                it.close()
            }
        }
    }

    /**
     * 写入sql结果
     */
    override fun writeSqlResult(
        tableName: String,
        sqlList: List<SqlResult>,
        scene: String?
    ) {
        sqlStorageList.forEach {
            it.writeSqlResult(tableName, sqlList, scene)
        }
    }

    /**
     * 写入原始文本
     */
    override fun writeRaw(
        content: String,
        scene: String?,
        statementType: StatementType?
    ) {
        sqlStorageList.forEach {
            it.writeRaw(content, scene, statementType)
        }
    }

    /**
     * 获取最终内容
     */
    override fun getFinalContent(
        scene: String?,
        statementType: StatementType?
    ): String? {
        return sqlStorageList.firstOrNull()?.getFinalContent(scene, statementType)
    }

    /**
     * 初始化方法
     */
    override fun init() {
        sqlStorageList.forEach {
            if (!it.isInitTriggered) {
                it.init()
            }
        }
    }
}