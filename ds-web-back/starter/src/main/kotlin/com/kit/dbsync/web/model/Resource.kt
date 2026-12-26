// Created by kitkack on 2025/12/2.
package com.kit.dbsync.web.model


import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Mapper
import java.util.*

@Table("db_sync_resources")
@Suppress("unused")
open class Resource {
    /**
     * 主键
     */
    @Id
    var id: String? = null

    /**
     * 资源内容
     */
    var res: ByteArray? = null


    /**
     * 创建时间
     */
    var createTime: Date? = null

    /**
     * 备注
     */
    var remark: String? = null

    /**
     * 文件类型
     */
    var fileType: String? = null


    /**
     * 是否生效
     */
    var flag: Boolean? = null
}

@Mapper
interface ResourceMapper : BaseMapper<Resource> {


    @Delete(
        """
        delete from db_sync_resources r where not exists (
            select 1 from db_sync_scene s where s.logo_id = r.id or s.bg_id = r.id
        ) and not exists (
            select 1 from db_sync_conf c where c.item = 'oauth' and c.json like concat('%', r.id, '%')
        )
    """
    )
    fun cleanUnusedResources()
}
