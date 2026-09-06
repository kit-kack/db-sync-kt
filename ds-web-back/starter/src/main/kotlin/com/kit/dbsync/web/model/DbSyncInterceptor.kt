// Created by kitkack on 2026/8/22.
package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import com.mybatisflex.core.handler.JacksonTypeHandler
import org.apache.ibatis.annotations.Mapper


typealias InterceptorCode = Map<String, String?>
typealias InterceptorParams = Map<String, String>

/**
 * 拦截器配置
 */
@Table("db_sync_interceptor")
class DbSyncInterceptor {
    /**
     * 拦截器名称
     */
    @Id
    var name: String? = null

    /**
     * 原始名称，编辑场景下用于支持重命名
     */
    @Column(ignore = true)
    var rawName: String? = null

    /**
     * 排序
     */
    var sort: Int? = null

    /**
     * 描述，场景配置选择该拦截器时回显提示
     */
    var description: String? = null

    /**
     * 拦截脚本配置
     * 格式参考 ScriptInterceptor:
     * {
     *   "data-full": "...",
     *   "data-diff": "...",
     *   "structure-full": "...",
     *   "structure-diff": "..."
     * }
     */
    @Column(typeHandler = JacksonTypeHandler::class)
    var code: InterceptorCode? = null

    /**
     * 统一参数，方便后续场景提示或者选中使用
     * {
     *   "param1": "描述",
     *   "param2": "描述2"
     * }
     */
    @Column(typeHandler = JacksonTypeHandler::class)
    var params: InterceptorParams? = null
}

@Mapper
interface DbSyncInterceptorMapper : BaseMapper<DbSyncInterceptor>
