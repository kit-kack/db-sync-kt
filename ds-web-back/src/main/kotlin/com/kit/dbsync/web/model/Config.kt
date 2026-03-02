package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import com.mybatisflex.core.handler.JacksonTypeHandler
import org.apache.ibatis.annotations.Mapper

@Table("db_sync_config")
class Config {
    /**
     * 配置项
     */
    @Id
    var item: String? = null

    /**
     * 配置项值
     */
    @Column(typeHandler = JacksonTypeHandler::class)
    var json: Map<String, Any?>? = null
}

@Mapper
interface ConfigMapper : BaseMapper<Config>