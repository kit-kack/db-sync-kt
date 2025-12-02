// Created by kitkack on 2025/12/2.
package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select


@Table("db_sync_visit")
open class Visit {

    /**
     * 访问会话id
     */
    @Id
    var sessionId: String? = null

    /**
     * 场景id
     */
    @Id
    var sceneId: String? = null
}



@Mapper
interface VisitMapper : BaseMapper<Visit>{

    @Select("""
        replace into db_sync_visit(session_id,scene_id) values (#{sessionId},#{sceneId})
    """)
    fun replaceInto(@Param("sessionId") sessionId: String, @Param("sceneId") sceneId: String)
}