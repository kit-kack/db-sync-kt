// Created by kitkack on 2025/12/7.
package com.kit.dbsync.web.model


import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.AdminView
import com.kit.dbsync.web.configuration.GeneralView
import com.mybatisflex.annotation.Column
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select

@Table("db_sync_module_template")
open class ModuleTemplate {
    /**
     * 父级key
     */
    @Id
    @JsonView(GeneralView::class)
    var parentKey: String = ""

    /**
     * 第一个key
     */
    @Id
    @JsonView(GeneralView::class)
    var key: String? = null

    /**
     * 配置场景
     */
    @Id
    @JsonView(GeneralView::class)
    var profile: String = ""

    /**
     * 所有配置场景列表
     */
    @JsonView(AdminView::class)
    @Column(ignore = true)
    var logicProfileList: List<String>? = null


    /**
     * 配置名称
     */
    @JsonView(GeneralView::class)
    var name: String? = null


    /**
     * 描述
     */
    @JsonView(GeneralView::class)
    var desc: String? = null


    /**
     * 语言
     */
    @JsonView(AdminView::class)
    var language: String? = null
    /**
     * 代码实现，只有管理员能够修改访问
     */
    @JsonView(AdminView::class)
    var code: String? = null
}

@Mapper
interface ModuleTemplateMapper : BaseMapper<ModuleTemplate>{

    @Select("""
        select *
        from db_sync_module_template dsmt
        where dsmt.parent_key = ''
    """)
    fun listAllRootTemplate(): List<ModuleTemplate>



    @Select("""
        select *
        from db_sync_module_template dsmt
        where ((dsmt.`key` = #{parentKey} and dsmt.parent_key = '') or dsmt.parent_key = #{parentKey}) and dsmt.profile = #{profile}
    """)
    fun listTemplateAsModule(@Param("parentKey") parentKey: String,@Param("profile") profile: String): List<Module>


    @Delete("""
        delete from db_sync_module_template dsmt
        where ((dsmt.`key` = #{parentKey} and dsmt.parent_key = '') or dsmt.parent_key = #{parentKey}) and dsmt.profile = #{profile}
    """)
    fun deleteTemplateWith(@Param("parentKey") parentKey: String,@Param("profile") profile: String)
}
