package com.kit.dbsync.core.event

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.result.SqlResult
import org.slf4j.event.Level
import org.springframework.context.ApplicationEvent

/**
 * 事件基类
 */
abstract class DbEvent(eventType: String) : ApplicationEvent("dbsync-$eventType") {
    @JvmField
    var configFlyweightId: String = ""

    @JvmField
    var profile: String = ""


    abstract fun log(): String
}

/**
 * 日志事件
 * @param content 日志内容
 * @param level 日志级别
 */
class LogEvent(val content: String, val level: Level = Level.TRACE) : DbEvent("log") {
    override fun log() = content
}

/**
 * 错误事件
 * @param content 错误内容
 * @param stackTrace 错误栈信息
 */
class ErrorEvent(
    val content: String,
    val stackTrace: String? = null,
    @JsonIgnore val throwable: Throwable
) : DbEvent("error") {
    override fun log() = content
}

/**
 * SQL生成事件
 * @param tableName 表名
 * @param result 多条SQL语句
 */
class SqlGenEvent(val tableName: String, val result: SqlResult) : DbEvent("sql-gen") {
    override fun log(): String {
        return "-- $tableName : ${result.sqlType.remark}\n${result.sql}"
    }
}


/**
 * 完成事件
 */
class FinishEvent private constructor() : DbEvent("finish") {
    override fun log(): String {
        return "完成"
    }

    companion object {
        val INSTANCE = FinishEvent()
    }
}