// Created by kitkack on 2026/1/29.
package com.kit.dbsync.web.api

import com.kit.dbsync.web.auth.SuperAdminVisit
import com.kit.dbsync.web.model.User
import com.kit.dbsync.web.service.UserService
import jakarta.validation.constraints.NotBlank
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/user")
class UserApiController(
    private val userService: UserService
) {

    /**
     * 获取用户列表
     */
    @GetMapping("/list")
    @SuperAdminVisit
    fun list(): List<User> {
        return userService.list()
    }


    data class UserVo(
        @field:NotBlank val username: String,
        @field:NotBlank val realname: String,
        @field:NotBlank val password: String
    )

    /**
     * 创建用户
     */
    @PostMapping
    @SuperAdminVisit
    fun addUser(@RequestBody @Validated user: UserVo) {
        userService.createUser(user.username, user.realname, user.password)
    }


    data class ChangeRoleVo(
        @field:NotBlank val username: String,
        val role: String?
    )

    /**
     * 修改用户角色
     */
    @PostMapping("/change-role")
    @SuperAdminVisit
    fun changeRole(@RequestBody changeRoleVo: ChangeRoleVo) {
        userService.changeRole(changeRoleVo.username, changeRoleVo.role)
    }


    data class UpdateUserVo(
        @field:NotBlank val realname: String
    )

    /**
     * 修改用户信息
     */
    @PutMapping("/{username}")
    @SuperAdminVisit
    fun updateUser(@PathVariable username: String, @RequestBody @Validated vo: UpdateUserVo) {
        userService.updateUser(username, vo.realname)
    }

    /**
     * 删除用户
     */
    @DeleteMapping("/{username}")
    @SuperAdminVisit
    fun deleteUser(@PathVariable username: String) {
        userService.deleteUser(username)
    }

    data class ResetPasswordVo(
        @field:NotBlank val username: String,
        @field:NotBlank val password: String
    )

    /**
     * 重置本地用户密码
     */
    @PostMapping("/reset-password")
    @SuperAdminVisit
    fun resetPassword(@RequestBody @Validated vo: ResetPasswordVo) {
        userService.resetPassword(vo.username, vo.password)
    }
}
