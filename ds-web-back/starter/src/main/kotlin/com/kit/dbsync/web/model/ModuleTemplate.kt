// Created by kitkack on 2025/12/7.
package com.kit.dbsync.web.model


import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.auth.AdminView
import com.kit.dbsync.web.auth.GeneralView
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
     * 模块域
     */
    @Id
    @JsonView(GeneralView::class)
    var domain: String = ""

    /**
     * 查找键
     */
    @Id
    @JsonView(GeneralView::class)
    var lookup: String = ""

    /**
     * 配置场景
     */
    @Id
    @JsonView(GeneralView::class)
    var profile: String = ""

    /**
     * 所有配置场景列表
     */
    @JsonView(GeneralView::class)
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

@Suppress("SqlDialectInspection")
@Mapper
interface ModuleTemplateMapper : BaseMapper<ModuleTemplate> {

    @Select(
        """
        select *
        from db_sync_module_template dsmt
        where dsmt.lookup = 'ROOT'
    """
    )
    fun listAllRootTemplate(): List<ModuleTemplate>


    @Select(
        """
        select *
        from db_sync_module_template dsmt
        where dsmt.domain = #{domain} and dsmt.profile = #{profile}
    """
    )
    fun listTemplateAsModule(@Param("domain") domain: String, @Param("profile") profile: String): List<Module>


    @Delete(
        """
        delete from db_sync_module_template 
        where domain = #{domain} and profile = #{profile}
    """
    )
    fun deleteTemplateWith(@Param("domain") domain: String, @Param("profile") profile: String)
}