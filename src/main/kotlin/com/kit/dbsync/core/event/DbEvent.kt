package com.kit.dbsync.core.event

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.gen.result.SqlResult
import org.springframework.context.ApplicationEvent

/**
 * 事件基类
 */
abstract class DbEvent(eventType: String) : ApplicationEvent("dbsync-$eventType"){
    @JvmField
    internal var configFlyweightId: String = ""
    @JvmField
    internal var profile: String = ""
}

/**
 * 日志事件
 * @param content 日志内容
 * @param env 环境
 */
class LogEvent(val content: String, val env: Env = Env.DEV) : DbEvent("log")

/**
 * 错误事件
 * @param content 错误内容
 * @param env 环境
 */
class ErrorEvent(val content: String, val env: Env = Env.DEV,@JsonIgnore val throwable: Throwable) : DbEvent("error")

/**
 * SQL生成事件
 * @param tableName 表名
 * @param result 多条SQL语句
 */
class SqlGenEvent(val tableName: String, val result: List<SqlResult>) : DbEvent("sql-gen")


/**
 * 完成事件
 */
class FinishEvent: DbEvent("finish")