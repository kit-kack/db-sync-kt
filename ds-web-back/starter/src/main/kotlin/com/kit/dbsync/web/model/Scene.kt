// Created by kitkack on 2025/12/2.
package com.kit.dbsync.web.model

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.auth.GeneralView
import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update


@Table("db_sync_scene")
@Suppress("unused")
open class Scene {
    /**
     * 主键
     */
    @Id
    @JsonView(GeneralView::class)
    var id: String? = null

    /**
     * 分组
     */
    @JsonView(GeneralView::class)
    var groupName: String? = null

    /**
     * 场景名称
     */
    @JsonView(GeneralView::class)
    var name: String? = null

    /**
     * 配置信息
     */
    @JsonView(GeneralView::class)
    var configuration: String? = null

    /**
     * logo图片资源id
     */
    @JsonView(GeneralView::class)
    var logoId: String? = null

    /**
     * 背景图片资源id
     */
    @JsonView(GeneralView::class)
    var bgId: String? = null

    /**
     * 排序
     */
    @JsonView(GeneralView::class)
    var sort: Int? = null

    /**
     * 访问策略：public-公开 auth-权限访问  draft-草稿
     */
    @JsonView(GeneralView::class)
    var policy: String? = null


    @Column(ignore = true)
    @JsonView(GeneralView::class)
    var moduleList: List<Module> = emptyList()

    /**
     * 复制来源场景id（仅新建场景时由前端传入，用于复制来源场景的配置、数据库密码与模块配置）
     *
     * 不落库，仅作为保存场景时的传输字段。
     */
    @Column(ignore = true)
    var copyFromSceneId: String? = null

    /**
     * 当前登录用户是否拥有该场景的编辑保存权限（运行时计算，不落库）
     *
     * 管理员与超级管理员恒为 true；其他用户取决于授权记录上的 can_edit。
     */
    @Column(ignore = true)
    @JsonView(GeneralView::class)
    var canEdit: Boolean = false

    @JsonIgnore
    var testPwd: String? = null

    @JsonIgnore
    var devPwd: String? = null
}

@Mapper
interface SceneMapper : BaseMapper<Scene> {

    @Select(
        """
      select count(1)
      from db_sync_scene s
      where s.id = #{sceneId}
          and (
             s.policy = 'public' 
                or ( s.policy = 'auth' and exists( select 1 from db_sync_invite v where v.scene_id = s.id and v.username = #{username} and v.oauth_platform = #{oauthPlatform}) )
          )
    """
    )
    fun countCurrentScene(
        @Param("username") username: String,
        @Param("oauthPlatform") oauthPlatform: String,
        @Param("sceneId") sceneId: String,
    ): Int


    @Select(
        """
       select s.*
       from db_sync_scene s
       where s.policy = 'public' 
            or ( s.policy = 'auth' and exists( select 1 from db_sync_invite v where v.scene_id = s.id and v.username = #{username} and v.oauth_platform = #{oauthPlatform}) )
       order by sort,id
    """
    )
    fun listAllWithPolicy(
        @Param("username") username: String,
        @Param("oauthPlatform") oauthPlatform: String,
    ): List<Scene>


    @Select(
        """
        select *
        from db_sync_scene
        order by sort,id
    """
    )
    fun listAll(): List<Scene>

    @Select(
        """
        select distinct group_name
        from db_sync_scene
        where group_name is not null
    """
    )
    fun listAllValidGroupNameList(): List<String>


    @Select(
        """
       select coalesce(max(sort),0)
       from db_sync_scene
    """
    )
    fun selectMaxSort(): Int

    /**
     * 同时更新场景所属分组与排序值（groupName 允许为 null，表示移出分组）
     */
    @Update(
        """
        update db_sync_scene
        set group_name = #{groupName}, sort = #{sort}
        where id = #{id}
    """
    )
    fun updateGroupAndSort(
        @Param("id") id: String,
        @Param("groupName") groupName: String?,
        @Param("sort") sort: Int,
    ): Int
}
