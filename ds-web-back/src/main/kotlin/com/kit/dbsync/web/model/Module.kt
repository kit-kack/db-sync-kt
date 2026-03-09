// Created by kitkack on 2025/12/7.
package com.kit.dbsync.web.model

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.AdminView
import com.kit.dbsync.web.configuration.GeneralView
import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Table("db_sync_module")
open class Module : ModuleTemplate() {
    /**
     * scene id
     */
    @Id
    @JsonView(AdminView::class)
    var sceneId: String? = null

    @JsonView(GeneralView::class)
    @Column(ignore = true)
    var subModuleList: List<Module> = mutableListOf()

    @JsonView(AdminView::class)
    var disabled: Boolean = false
}

@Mapper
interface ModuleMapper : BaseMapper<Module> {


    @Select(
        """
        select *
        from db_sync_module dsm
        where dsm.scene_id = #{sceneId}
    """
    )
    fun listAllOfScene(@Param("sceneId") sceneId: String): List<Module>


    @Select(
        """
        select *
        from db_sync_module dsm
        where dsm.scene_id = #{sceneId} and dsm.domain = #{domain}
    """
    )
    fun listAllOfSceneDomain(@Param("sceneId") sceneId: String, @Param("domain") domain: String): List<ModuleTemplate>


    @Update(
        """
        update db_sync_module set profile = #{profile}
        where scene_id = #{sceneId} and domain = #{domain}
    """
    )
    fun updateProfile(
        @Param("sceneId") sceneId: String,
        @Param("domain") domain: String,
        @Param("profile") profile: String
    )
}