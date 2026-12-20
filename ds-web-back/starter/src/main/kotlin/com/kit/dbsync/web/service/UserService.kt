package com.kit.dbsync.web.service

import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
import com.kit.dbsync.web.auth.UserRoleService
import com.kit.dbsync.web.model.User
import com.kit.dbsync.web.model.UserMapper
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.kproperty.eq
import org.springframework.beans.factory.annotation.Value
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 用户服务
 */
@Service
class UserService(
    private val userMapper: UserMapper,
    @param:Value($$"${db-sync.superadmin.username}") private val superadminUsername: String,
    private val securityService: SecurityService
) : UserRoleService {

    /**
     * 获取用户列表
     */
    @Transactional(readOnly = true)
    fun list(): List<User> {
        return userMapper.selectAll().sortedBy { it.username }
    }


    /**
     * 创建用户
     */
    @Transactional
    fun createUser(username: String, realname: String, password: String) {
        check(superadminUsername != username) {
            "用户名不能与超级管理员用户名相同"
        }
        check(userMapper.selectCountByCondition(User::username eq username) == 0L) {
            "用户已存在"
        }
        val genSalt = WebMisc.nanoid()
        val userEntity = User().apply {
            this.username = username
            this.realname = realname
            this.salt = genSalt
            this.password = securityService.encrypt(password, genSalt)
        }
        check(userMapper.insert(userEntity) > 0) {
            "用户添加失败"
        }
    }

    /**
     * 获取当前登录用户信息
     */
    @Transactional(readOnly = true)
    fun getCurrentUser(username: String): User {
        if (superadminUsername == username) {
            return User().apply {
                this.username = username
                this.role = UserRole.SUPER_ADMIN.value
            }
        }
        return checkNotNull(userMapper.selectOneByCondition(User::username eq username)) {
            "用户不存在"
        }
    }

    /**
     * 获取用户展示名称（真实姓名）；超级管理员使用固定显示名称，不返回登录用户名
     */
    @Transactional(readOnly = true)
    fun getDisplayName(username: String?): String? {
        val loginName = username?.trim().orEmpty()
        if (loginName.isEmpty()) {
            return null
        }
        if (superadminUsername == loginName) {
            return "超级管理员"
        }
        val user = userMapper.selectOneByCondition(User::username eq loginName)
        return user?.realname?.takeIf { it.isNotBlank() }
    }

    /**
     * 获取用户角色
     */
    @Cacheable(cacheNames = ["user.role"], key = "#username")
    @Transactional(readOnly = true)
    override fun getRole(username: String): String? {
        if (superadminUsername == username) {
            return UserRole.SUPER_ADMIN.value
        }
        val user = userMapper.selectOneByCondition(User::username eq username)
        return if (user == null) {
            UserRole.DISABLED.value
        } else {
            user.role
        }
    }

    /**
     * 修改用户角色
     */
    @CacheEvict(cacheNames = ["user.role"], key = "#username")
    @Transactional
    fun changeRole(username: String, role: String?) {
        check(superadminUsername != username) {
            "超级管理员不支持该操作"
        }
        val user = userMapper.selectOneByCondition(User::username eq username)
        check(user != null) {
            "用户不存在"
        }
        user.role = role
        check(userMapper.update(user) > 0) {
            "用户角色修改失败"
        }
    }

    /**
     * 修改用户信息
     */
    @Transactional
    fun updateUser(username: String, realname: String) {
        check(superadminUsername != username) {
            "超级管理员不支持该操作"
        }
        val user = checkNotNull(userMapper.selectOneByCondition(User::username eq username)) {
            "用户不存在"
        }
        user.realname = realname
        check(userMapper.update(user) > 0) {
            "用户信息修改失败"
        }
    }

    /**
     * 删除用户
     */
    @CacheEvict(cacheNames = ["user.role"], key = "#username")
    @Transactional
    fun deleteUser(username: String) {
        check(superadminUsername != username) {
            "超级管理员不支持该操作"
        }
        check(userMapper.deleteByCondition(User::username eq username) > 0) {
            "用户删除失败"
        }
    }

    /**
     * 重置本地用户密码
     */
    @Transactional
    fun resetPassword(username: String, password: String) {
        check(superadminUsername != username) {
            "超级管理员不支持该操作"
        }
        check(password.length >= 6) {
            "密码至少6位"
        }
        val user = checkNotNull(userMapper.selectOneByCondition(User::username eq username)) {
            "用户不存在"
        }
        check(user.oauthPlatform.isNullOrBlank()) {
            "仅本地用户支持重置密码"
        }
        val genSalt = WebMisc.nanoid()
        user.salt = genSalt
        user.password = securityService.encrypt(password, genSalt)
        check(userMapper.update(user) > 0) {
            "密码重置失败"
        }
    }


}
