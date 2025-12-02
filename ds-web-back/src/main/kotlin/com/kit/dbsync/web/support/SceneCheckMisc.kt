// Created by kitkack on 2025/12/2.
package com.kit.dbsync.web.support

import com.kit.dbsync.web.model.SceneMapper
import org.springframework.stereotype.Service

@Service
class SceneCheckMisc(
    private val adminSessionHolder: AdminSessionHolder,
    private val sceneMapper: SceneMapper
) {
    companion object{
        val INSTANCE by lazy {
            Context.bean<SceneCheckMisc>()
        }
    }

    /**
     * 校验是否能操作场景
     */
    fun checkSceneOperate(sceneId: String){
        if(adminSessionHolder.isAdminVisit()){
            return
        }
        // 查询是否有权限操作
        val sessionId = WebMisc.getCurrentSessionId()

        check(sceneMapper.countCurrentScene(sessionId, sceneId) > 0){
            "无权限操作场景"
        }
    }
}