// Created by kitkack on 2026/1/29.
package com.kit.dbsync.web.api

import cn.dev33.satoken.stp.StpUtil
import com.kit.dbsync.core.utils.Lookup
import com.kit.dbsync.web.configuration.AdminVisit
import com.kit.dbsync.web.configuration.UserVisit
import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.condition.and
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.kproperty.`in`
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime


internal val INVITE_ATTRS_USER = Lookup<Invite, User?>("user")


@Controller
class InviteApiController(
    private val inviteMapper: InviteMapper,
    private val inviteCodeMapper: InviteCodeMapper,
    private val userMapper: UserMapper
) {

    @RequestMapping("/invite/{inviteCode}")
    @UserVisit
    @Transactional
    fun invite(@PathVariable inviteCode: String): String{
        // 管理员跳过
        if(UserRole.ADMIN.isCurrentUserScoped()){
             return "redirect:/"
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
        return "redirect:/"
    }


    
    data class GenerateInviteCodeRequest(
        @field:NotBlank val sceneId: String,
        val inviteRole: String?,
        val day: Long?,
        val count: Int?
    )


    /**
     * 生成邀请码
     */
    @PostMapping("/api/invite/generate")
    @AdminVisit
    @ResponseBody
    @Transactional
    fun generateInviteCode(@RequestBody @Validated request: GenerateInviteCodeRequest): InviteCode {
        // 生成唯一的邀请码
        var inviteCode: String
        do {
            inviteCode = WebMisc.nanoid()
        } while (inviteCodeMapper.selectOneByCondition(InviteCode::inviteCode eq inviteCode) != null)

        val inviteCodeEntity = InviteCode().apply {
            this.inviteCode = inviteCode
            this.sceneId = request.sceneId
            this.inviteRole = request.inviteRole
            this.expireTime = if (request.day != null) LocalDateTime.now().plusDays(request.day) else null
            this.remainCount = request.count
        }

        check(inviteCodeMapper.insert(inviteCodeEntity) > 0) {
            "邀请码生成失败"
        }
        return inviteCodeEntity
    }




    data class SceneInviteResponse(
        val inviteCodeList: List<InviteCode>,
        val userList: List<Invite>
    )


    /**
     * 获取场景下所有邀请码及下属用户
     */
    @GetMapping("/api/invite/list/{sceneId}")
    @ResponseBody
    @AdminVisit
    fun listInviteCodesByScene(@PathVariable sceneId: String): SceneInviteResponse {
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
        return SceneInviteResponse(inviteCodes, invites)
    }

    /**
     * 删除邀请码
     */
    @DeleteMapping("/api/invite/{inviteCode}")
    @AdminVisit
    @ResponseBody
    @Transactional
    fun deleteInviteCode(@PathVariable inviteCode: String){
        check(inviteCodeMapper.deleteById(inviteCode) > 0) { "邀请码删除失败" }
    }



    data class DeleteInviteUserRequest(
        @field:NotBlank val sceneId: String,
        @field:NotEmpty val userList: List<String>
    )

    /**
     * 批量移除用户邀请码
     */
    @PostMapping("/api/invite/delete")
    @AdminVisit
    @ResponseBody
    @Transactional
    fun deleteInviteCodes(@RequestBody @Validated request: DeleteInviteUserRequest) {
        check(inviteMapper.deleteByCondition(
            (Invite::sceneId eq request.sceneId)
                    and (Invite::username `in` request.userList)
        ) > 0) { "删除失败" }
    }
}