// Created by kitkack on 2025/12/2.
package com.kit.dbsync.web.model

import cn.dev33.satoken.stp.StpUtil
import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.GeneralView
import com.kit.dbsync.web.support.Constants
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import com.mybatisflex.core.service.IService
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.mapper.query
import com.mybatisflex.kotlin.extensions.wrapper.whereWith
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional


@Table("db_sync_scene")
@Suppress("unused")
open class Scene{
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
    var moduleList: List<Module>  = emptyList()

    @JsonIgnore
    var testPwd: String? = null

    @JsonIgnore
    var devPwd: String? = null
}

@Mapper
interface SceneMapper : BaseMapper<Scene>{

    @Select("""
      select count(1)
      from db_sync_scene s
      where s.id = #{sceneId}
          and (
             s.policy = 'public' 
                or ( s.policy = 'auth' and exists( select 1 from db_sync_invite v where v.scene_id = s.id and v.username = #{username}) )
          )
    """)
    fun countCurrentScene(@Param("username") username: String, @Param("sceneId") sceneId: String): Int



    @Select("""
       select s.*
       from db_sync_scene s
       where s.policy = 'public' 
            or ( s.policy = 'auth' and exists( select 1 from db_sync_invite v where v.scene_id = s.id and v.username = #{username}) )
       order by sort,id
    """)
    fun listAllWithPolicy(@Param("username") username: String): List<Scene>


    @Select("""
        select *
        from db_sync_scene
        order by sort,id
    """)
    fun listAll(): List<Scene>

    @Select("""
        select distinct group_name
        from db_sync_scene
        where group_name is not null
    """)
    fun listAllValidGroupNameList(): List<String>


    @Select("""
       select coalesce(max(sort),0)
       from db_sync_scene
    """)
    fun selectMaxSort(): Int
}

@Service
class SceneService(
    private val sceneMapper: SceneMapper,
    private val moduleService: ModuleService,
    private val moduleTemplateMapper: ModuleTemplateMapper,
    private val inviteMapper: InviteMapper,
    private val inviteCodeMapper: InviteCodeMapper
) : IService<Scene> {
    override fun getMapper() = sceneMapper

    /**
     * 查询初始化的配置文件内容
     */
    fun queryInitConfiguration(profile: String): String{
        val list = moduleTemplateMapper.query {
            select(ModuleTemplate::code)
            whereWith {
                (ModuleTemplate::domain eq Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN)
                    .and(ModuleTemplate::lookup eq Constants.Modules.MODULE_GENERAL_SYNC_LOOKUP)
                    .and(ModuleTemplate::profile eq profile)
            }
        }

        if(list.isEmpty()){
            return ""
        }
        return list[0].code ?: ""
    }


    /**
     * 初始化场景
     */
    fun initScene(initialScene: Scene): Scene {
        val newMaxSort = sceneMapper.selectMaxSort() + 1
        val profile = initialScene.moduleList.firstOrNull { it.domain == Constants.Modules.MODULE_GENERAL_SYNC_DOMAIN }?.profile ?: Constants.Modules.DEFAULT_PROFILE
        val scene = Scene()
        scene.id = WebMisc.globalId()
        scene.name = initialScene.name
        scene.configuration = this.queryInitConfiguration(profile)
        scene.sort = newMaxSort
        scene.policy = initialScene.policy
        scene.groupName = initialScene.groupName
        sceneMapper.insert(scene)
        return scene
    }

    /**
     * 保存场景以及模块
     */
    @Transactional
    fun saveScene(scene: Scene): Scene{
        val finalScene = if(scene.id == null){
            this.initScene(scene)
        }else{
            sceneMapper.update(scene,true)
            scene
        }
        moduleService.saveModuleListOfScene(finalScene.id!!, scene.moduleList)
        return finalScene
    }


    /**
     * 查询场景详情
     */
    fun detail(sceneId: String): Scene{
        this.checkSceneOperate(sceneId)
        val scene = sceneMapper.selectOneById(sceneId)
        if(scene != null){
            scene.moduleList = moduleService.listAllOfScene(sceneId)
        }
        return scene
    }


    /**
     * 校验是否能操作场景
     */
    private fun checkSceneOperate(sceneId: String){
        if(UserRole.ADMIN.isCurrentUserScoped()){
            return
        }
        check(sceneMapper.countCurrentScene(StpUtil.getLoginIdAsString(), sceneId) > 0){
            "无权限操作场景"
        }
    }

    /**
     * 删除场景
     */
    @Transactional
    fun deleteScene(sceneId: String){
        sceneMapper.deleteById(sceneId)
        inviteMapper.deleteByCondition(Invite::sceneId eq sceneId)
        inviteCodeMapper.deleteByCondition(InviteCode::sceneId eq sceneId)
        moduleService.mapper.deleteByCondition(Module::sceneId eq sceneId)
    }
}
