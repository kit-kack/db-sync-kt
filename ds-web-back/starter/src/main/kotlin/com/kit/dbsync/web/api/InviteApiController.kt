// Created by kitkack on 2026/1/29.
package com.kit.dbsync.web.api

import com.kit.dbsync.core.utils.Lookup
import com.kit.dbsync.web.auth.AdminVisit
import com.kit.dbsync.web.auth.UserVisit
import com.kit.dbsync.web.model.Invite
import com.kit.dbsync.web.model.InviteCode
import com.kit.dbsync.web.model.User
import com.kit.dbsync.web.service.InviteService
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*


internal val INVITE_ATTRS_USER = Lookup<Invite, User>("user")


@RestController
@RequestMapping("/api/invite")
class InviteApiController(
    private val inviteService: InviteService
) {

    /**
     * 获取授权码对应的场景信息（不消耗授权码）
     */
    @GetMapping("/{inviteCode}")
    @UserVisit
    fun getInviteInfo(@PathVariable inviteCode: String): InviteService.InviteSceneInfo {
        return inviteService.getInviteInfo(inviteCode)
    }

    /**
     * 使用授权码
     */
    @PutMapping("/{inviteCode}")
    @UserVisit
    fun useInviteCode(@PathVariable inviteCode: String): String? {
        return inviteService.useInviteCode(inviteCode)
    }


    data class GenerateInviteCodeRequest(
        @field:NotBlank val sceneId: String,
        val inviteRole: String?,
        val day: Long?,
        val count: Int?,
        /**
         * 是否允许使用该授权码加入的用户编辑保存场景配置，缺省为 false（仅可查看）
         */
        val canEdit: Boolean? = null
    )


    /**
     * 生成授权码
     */
    @PostMapping("/generate")
    @AdminVisit
    fun generateInviteCode(@RequestBody @Validated request: GenerateInviteCodeRequest): InviteCode {
        return inviteService.generateInviteCode(
            request.sceneId,
            request.inviteRole,
            request.day,
            request.count,
            request.canEdit
        )
    }


    /**
     * 获取场景下所有授权码及下属用户
     */
    @GetMapping("/list/{sceneId}")
    @AdminVisit
    fun listInviteCodesByScene(@PathVariable sceneId: String): InviteService.SceneInviteResult {
        return inviteService.listInviteCodesByScene(sceneId)
    }

    /**
     * 删除授权码
     */
    @DeleteMapping("/{inviteCode}")
    @AdminVisit
    fun deleteInviteCode(@PathVariable inviteCode: String) {
        inviteService.deleteInviteCode(inviteCode)
    }


    data class InviteUserRequest(
        @field:NotBlank val username: String,
        val oauthPlatform: String? = null,
    )

    data class DeleteInviteUserRequest(
        @field:NotBlank val sceneId: String,
        @field:NotEmpty val userList: List<InviteUserRequest>
    )

    /**
     * 批量移除用户授权码
     */
    @PostMapping("/delete")
    @AdminVisit
    fun deleteInviteCodes(@RequestBody @Validated request: DeleteInviteUserRequest) {
        inviteService.deleteInviteCodes(
            request.sceneId,
            request.userList.map { it.username to it.oauthPlatform }
        )
    }

    data class UpdateInviteEditPermissionRequest(
        @field:NotBlank val sceneId: String,
        @field:NotBlank val username: String,
        val oauthPlatform: String? = null,
        val canEdit: Boolean = false
    )

    /**
     * 切换已授权用户的编辑保存权限
     */
    @PostMapping("/edit-permission")
    @AdminVisit
    fun updateInviteEditPermission(@RequestBody @Validated request: UpdateInviteEditPermissionRequest) {
        inviteService.updateInviteEditPermission(
            request.sceneId,
            request.username,
            request.oauthPlatform,
            request.canEdit,
        )
    }
}
