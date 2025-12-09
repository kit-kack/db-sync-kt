// Created by kitkack on 2025/12/2.
package com.kit.dbsync.web.model

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.GeneralView
import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select


@Table("db_sync_scene")
open class Scene{
    /**
     * 主键
     */
    @Id
    @JsonView(GeneralView::class)
    var id: String? = null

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
    var moduleList: List<Module>  = emptyList()
}

@Mapper
interface SceneMapper : BaseMapper<Scene>{

    @Select("""
      select count(1)
      from db_sync_scene s
      where s.id = #{sceneId}
          and (
             s.policy = 'public' 
                or ( s.policy = 'auth' and exists( select 1 from db_sync_visit v where v.scene_id = s.id and v.session_id = #{sessionId}) )
          )
    """)
    fun countCurrentScene(@Param("sessionId") sessionId: String, @Param("sceneId") sceneId: String): Int



    @Select("""
       select s.*
       from db_sync_scene s
       where s.policy = 'public' 
            or ( s.policy = 'auth' and exists( select 1 from db_sync_visit v where v.scene_id = s.id and v.session_id = #{sessionId}) )
       order by sort,id
    """)
    fun listAllWithPolicy(@Param("sessionId") sessionId: String): List<Scene>


    @Select("""
        select *
        from db_sync_scene
        order by sort,id
    """)
    fun listAll(): List<Scene>


    @Select("""
       select coalesce(max(sort),0)
       from db_sync_scene
    """)
    fun selectMaxSort(): Int
}