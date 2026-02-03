package com.kit.dbsync.web.service

import cn.dev33.satoken.stp.StpUtil
import com.kit.dbsync.web.api.INVITE_ATTRS_USER
import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.RoleChecker
import com.kit.dbsync.web.support.UserRole
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.condition.and
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.kproperty.`in`
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class InviteService(
    private val inviteMapper: InviteMapper,
    private val inviteCodeMapper: InviteCodeMapper,
    private val userMapper: UserMapper,
    private val sceneMapper: SceneMapper
) {

    /**
     * 使用邀请码
     */
    @Transactional
    fun useInviteCode(inviteCode: String) {
        // 管理员跳过
        if(RoleChecker.hasRoleForCurrentUser(UserRole.ADMIN)){
            return
        }
        // 判断邀请码是否存在
        val inviteCodeEntity = inviteCodeMapper.selectOneByCondition(InviteCode::inviteCode eq inviteCode)
        check(inviteCodeEntity != null && inviteCodeEntity.ensureValid()){
            "邀请码不存在或已无效"
        }

        val inviteEntity = inviteMapper.selectOneByCondition(
            (Invite::inviteCode eq inviteCode)
                    and (Invite::username eq StpUtil.getLoginId())
        )
        if(inviteEntity == null){
            // 添加邀请
            val newInvite = Invite().apply {
                this.inviteCode = inviteCode
                this.sceneId = inviteCodeEntity.sceneId
                this.username = StpUtil.getLoginIdAsString()
                this.inviteRole = inviteCodeEntity.inviteRole
                this.createTime = LocalDateTime.now()
            }
            check(inviteMapper.insert(newInvite) > 0){
                "添加邀请失败"
            }
            // 减少剩余次数
            if(inviteCodeEntity.remainCount != null){
                inviteCodeEntity.remainCount = inviteCodeEntity.remainCount!! - 1
                inviteCodeMapper.update(inviteCodeEntity)
            }
        }
    }

    /**
     * 生成邀请码
     */
    @Transactional
    fun generateInviteCode(sceneId: String, inviteRole: String?, days: Long?, count: Int?): InviteCode {
        checkNotNull(sceneMapper.selectOneById(sceneId)){
            "场景不存在"
        }
        // 生成唯一的邀请码
        var inviteCode: String
        do {
            inviteCode = WebMisc.nanoid()
        } while (inviteCodeMapper.selectOneByCondition(InviteCode::inviteCode eq inviteCode) != null)

        val inviteCodeEntity = InviteCode().apply {
            this.inviteCode = inviteCode
            this.sceneId = sceneId
            this.inviteRole = inviteRole
            this.expireTime = if (days != null) LocalDateTime.now().plusDays(days) else null
            this.remainCount = count
        }

        check(inviteCodeMapper.insert(inviteCodeEntity) > 0) {
            "邀请码生成失败"
        }
        return inviteCodeEntity
    }


    data class SceneInviteResult(
        val inviteCodeList: List<InviteCode>,
        val userList: List<Invite>
    )

    /**
     * 获取场景下所有邀请码及下属用户
     */
    @Transactional(readOnly = true)
    fun listInviteCodesByScene(sceneId: String): SceneInviteResult {
        // 查询指定场景的所有邀请码
        val inviteCodes = inviteCodeMapper.selectListByCondition(InviteCode::sceneId eq sceneId)
        val invites = inviteMapper.selectListByCondition(Invite::sceneId eq sceneId)

        // 获取所有用户信息用于关联查询
        val userNameSet = invites.map { it.username!! }.toSet()
        val allUsers = if(userNameSet.isNotEmpty()){
            userMapper.selectListByCondition(User::username `in` userNameSet)
                .associateBy { it.username!! }
        }else {
            emptyMap()
        }
        invites.forEach { invite ->
            invite.attrs[INVITE_ATTRS_USER] = allUsers[invite.username]
        }
        return SceneInviteResult(inviteCodes, invites)
    }

    /**
     * 删除邀请码
     */
    @Transactional
    fun deleteInviteCode(inviteCode: String){
        check(inviteCodeMapper.deleteById(inviteCode) > 0) { "邀请码删除失败" }
    }


    /**
     * 批量移除用户邀请码
     */
    @Transactional
    fun deleteInviteCodes(sceneId: String, userList: List<String>) {
        check(inviteMapper.deleteByCondition(
            (Invite::sceneId eq sceneId)
                    and (Invite::username `in` userList)
        ) > 0) { "删除失败" }
    }
}