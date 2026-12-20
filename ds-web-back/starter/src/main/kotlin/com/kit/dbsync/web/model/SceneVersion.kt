package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import com.mybatisflex.core.handler.JacksonTypeHandler
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import java.time.LocalDateTime

/**
 * 场景历史版本快照
 *
 * 每次场景配置发生变化时保存一份完整快照，用于查看历史、对比与恢复。
 * 数据库密码随快照一并保存，但不会通过接口返回给前端。
 */
@Table("db_sync_scene_version")
class SceneVersion {
    /**
     * 主键
     */
    @Id
    var id: String? = null

    /**
     * 场景id
     */
    var sceneId: String? = null

    /**
     * 场景内递增的版本号
     */
    var versionNo: Int? = null

    /**
     * 场景配置 YAML（已脱敏，不含数据库密码）
     */
    var configuration: String? = null

    /**
     * 主配置（动态表配置结构）
     */
    @Column(typeHandler = JacksonTypeHandler::class)
    var confMain: ConfJson? = null

    /**
     * 测试库连接配置
     */
    @Column(typeHandler = JacksonTypeHandler::class)
    var confTest: ConfJson? = null

    /**
     * 开发库连接配置
     */
    @Column(typeHandler = JacksonTypeHandler::class)
    var confDev: ConfJson? = null

    /**
     * 测试库密码
     */
    var testPwd: String? = null

    /**
     * 开发库密码
     */
    var devPwd: String? = null

    /**
     * 版本说明
     */
    var remark: String? = null

    /**
     * 操作人
     */
    var operatorName: String? = null

    /**
     * 创建时间
     */
    var createTime: LocalDateTime? = null
}

@Mapper
interface SceneVersionMapper : BaseMapper<SceneVersion> {

    @Select(
        """
        select coalesce(max(version_no), 0)
        from db_sync_scene_version
        where scene_id = #{sceneId}
        """
    )
    fun selectMaxVersionNo(@Param("sceneId") sceneId: String): Int
}
