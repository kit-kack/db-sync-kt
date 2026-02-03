// Created by kitkack on 2026/1/29.
package com.kit.dbsync.web.api

import cn.dev33.satoken.stp.StpUtil
import com.kit.dbsync.core.utils.Lookup
import com.kit.dbsync.web.configuration.AdminVisit
import com.kit.dbsync.web.model.Invite
import com.kit.dbsync.web.model.InviteCode
import com.kit.dbsync.web.model.User
import com.kit.dbsync.web.service.InviteService
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import org.springframework.stereotype.Controller
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*


internal val INVITE_ATTRS_USER = Lookup<Invite, User?>("user")


@Controller
class InviteApiController(
    private val inviteService: InviteService
) {

    /**
     * 使用邀请码
     */
    @RequestMapping("/invite/{inviteCode}")
    fun invite(@PathVariable inviteCode: String): String{
        check(StpUtil.isLogin()){
            "请先登录后再使用邀请码"
        }
        inviteService.useInviteCode(inviteCode)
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
    fun generateInviteCode(@RequestBody @Validated request: GenerateInviteCodeRequest): InviteCode {
        return inviteService.generateInviteCode(request.sceneId,request.inviteRole,request.day,request.count)
    }




    /**
     * 获取场景下所有邀请码及下属用户
     */
    @GetMapping("/api/invite/list/{sceneId}")
    @ResponseBody
    @AdminVisit
    fun listInviteCodesByScene(@PathVariable sceneId: String): InviteService.SceneInviteResult {
        return inviteService.listInviteCodesByScene(sceneId)
    }

    /**
     * 删除邀请码
     */
    @DeleteMapping("/api/invite/{inviteCode}")
    @AdminVisit
    @ResponseBody
    fun deleteInviteCode(@PathVariable inviteCode: String){
        inviteService.deleteInviteCode(inviteCode)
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
    fun deleteInviteCodes(@RequestBody @Validated request: DeleteInviteUserRequest) {
        inviteService.deleteInviteCodes(request.sceneId,request.userList)
    }
}