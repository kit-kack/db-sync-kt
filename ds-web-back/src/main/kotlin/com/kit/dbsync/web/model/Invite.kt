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
     * 场景id
     */
    @Id
    var sceneId: String? = null

    /**
     * 邀请码
     */
    var inviteCode: String? = null

    /**
     * 邀请角色
     */
    var inviteRole: String? = null

    /**
     * 创建时间
     */
    @Suppress("unused")
    var createTime: LocalDateTime? = null
}


@Mapper
interface InviteMapper : BaseMapper<Invite>