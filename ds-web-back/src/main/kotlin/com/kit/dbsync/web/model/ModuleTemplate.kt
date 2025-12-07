// Created by kitkack on 2025/12/7.
package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper

@Table("db_sync_module_template")
open class ModuleTemplate {
    /**
     * 父级key
     */
    @Id
    var parentKey: String = ""

    /**
     * 第一个key
     */
    @Id
    var key: String? = null


    /**
     * 配置名称
     */
    var name: String? = null


    /**
     * 描述
     */
    var desc: String? = null

    /**
     * 代码实现，只有管理员能够修改访问
     */
    var code: String? = null
}

@Mapper
interface ModuleTemplateMapper : BaseMapper<ModuleTemplate>