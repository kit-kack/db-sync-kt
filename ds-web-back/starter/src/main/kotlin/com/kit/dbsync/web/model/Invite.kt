// Created by kitkack on 2026/1/29.
package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Table("db_sync_invite")
class Invite : AbstractAttrs<Invite>() {
    /**
     * 用户
     */
    @Id
    var username: String? = null

    /**
     * 登录方式（本地用户为 local）
     */
    @Id
    var oauthPlatform: String? = null

    /**
     * 场景id
     */
    @Id
    var sceneId: String? = null

    /**
     * 授权码
     */
    var inviteCode: String? = null

    /**
     * 授权角色
     */
    var inviteRole: String? = null

    /**
     * 是否允许编辑保存该场景的配置（false 时仅可查看）
     */
    var canEdit: Boolean? = null

    /**
     * 创建时间
     */
    @Suppress("unused")
    var createTime: LocalDateTime? = null
}


@Mapper
interface InviteMapper : BaseMapper<Invite>
