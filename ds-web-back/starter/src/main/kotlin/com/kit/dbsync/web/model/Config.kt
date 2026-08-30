package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import com.mybatisflex.core.handler.JacksonTypeHandler
import org.apache.ibatis.annotations.Mapper


typealias ConfJson = Map<String, Any?>

@Table("db_sync_conf")
class Config {
    /**
     * 配置项
     */
    @Id
    var item: String? = null

    /**
     * 场景id
     */
    @Id
    var sceneId: String? = null

    /**
     * 配置项值
     */
    @Column(typeHandler = JacksonTypeHandler::class)
    var json: ConfJson? = null
}

@Mapper
interface ConfigMapper : BaseMapper<Config>