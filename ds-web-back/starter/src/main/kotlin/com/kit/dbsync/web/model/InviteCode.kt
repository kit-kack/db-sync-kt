// Created by kitkack on 2026/1/29.
package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Table("db_sync_invite_code")
class InviteCode {

    /**
     * 授权码
     */
    @Id
    var inviteCode: String? = null

    /**
     * 场景id
     */
    var sceneId: String? = null


    /**
     * 授予角色
     */
    var inviteRole: String? = null

    /**
     * 使用该授权码加入时是否允许编辑保存场景配置（false 时仅可查看）
     */
    var canEdit: Boolean? = null

    /**
     * 过期时间
     */
    var expireTime: LocalDateTime? = null


    /**
     * 剩余次数
     */
    var remainCount: Int? = null


    /**
     * 判断是否有效
     */
    fun ensureValid(): Boolean {
        if (remainCount != null && remainCount == 0) {
            return false
        }
        if (expireTime != null && expireTime!!.isBefore(LocalDateTime.now())) {
            return false
        }
        return true
    }

}

@Mapper
interface InviteCodeMapper : BaseMapper<InviteCode>