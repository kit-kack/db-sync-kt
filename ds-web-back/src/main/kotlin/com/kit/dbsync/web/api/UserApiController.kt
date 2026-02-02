// Created by kitkack on 2026/1/29.
package com.kit.dbsync.web.api

import com.kit.dbsync.web.configuration.SuperAdminVisit
import com.kit.dbsync.web.model.User
import com.kit.dbsync.web.model.UserMapper
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.kproperty.eq
import jakarta.validation.constraints.NotBlank
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/user")
@SuperAdminVisit
class UserApiController(
    private val userMapper: UserMapper
) {

    /**
     * 获取用户列表
     */
    @GetMapping("/list")
    fun list(): List<User> {
        return userMapper.selectAll().sortedBy { it.username }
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
    @Transactional
    fun addUser(@RequestBody @Validated user: UserVo){
        check(userMapper.selectCountByCondition(User::username eq user.username) == 0L){
            "用户已存在"
        }
        val genSalt = WebMisc.nanoid()
        val userEntity = User().apply {
            username = user.username
            realname = user.realname
            salt = genSalt
            password = WebMisc.encrypt(user.password,genSalt)
        }
        check(userMapper.insert(userEntity) > 0){
            "用户添加失败"
        }
    }


    data class ChangeRoleVo(
        @field:NotBlank val username: String,
        val role: String?
    )

    /**
     * 修改用户角色
     */
    @PostMapping("/change-role")
    fun changeRole(@RequestBody changeRoleVo: ChangeRoleVo){
        val user = userMapper.selectOneByCondition(User::username eq changeRoleVo.username)
        check(user != null){
            "用户不存在"
        }
        user.role = changeRoleVo.role
        check(userMapper.update(user) > 0){
            "用户角色修改失败"
        }
    }


    /**
     * 删除用户
     */
    @DeleteMapping("/{username}")
    fun deleteUser(@PathVariable username: String){
        check(userMapper.deleteByCondition(User::username eq username) > 0){
            "用户删除失败"
        }
    }
}