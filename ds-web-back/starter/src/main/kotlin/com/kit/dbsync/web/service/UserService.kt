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
        return userMapper.selectAll()
            .sortedWith(compareBy({ it.username }, { it.oauthPlatform ?: "" }))
    }


    /**
     * 创建本地用户
     */
    @Transactional
    fun createUser(username: String, realname: String, password: String) {
        check(superadminUsername != username) {
            "用户名不能与超级管理员用户名相同"
        }
        val localExists = userMapper.selectListByCondition(User::username eq username)
            .any { User.isLocalOAuthPlatform(it.oauthPlatform) }
        check(!localExists) {
            "本地用户已存在"
        }
        val genSalt = WebMisc.nanoid()
        val userEntity = User().apply {
            this.username = username
            this.realname = realname
            this.salt = genSalt
            this.password = securityService.encrypt(password, genSalt)
            this.oauthPlatform = User.LOCAL_OAUTH_PLATFORM
        }
        check(userMapper.insert(userEntity) > 0) {
            "用户添加失败"
        }
    }

    /**
     * 获取当前登录用户信息
     */
    @Transactional(readOnly = true)
    fun getCurrentUser(username: String, oauthPlatform: String? = null): User {
        val platform = normalizePlatform(oauthPlatform)
        if (superadminUsername == username && platform == null) {
            return User().apply {
                this.username = username
                this.role = UserRole.SUPER_ADMIN.value
            }
        }
        return checkNotNull(findUser(username, platform)) {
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
        val users = userMapper.selectListByCondition(User::username eq loginName)
        val user = users.firstOrNull { User.isLocalOAuthPlatform(it.oauthPlatform) } ?: users.firstOrNull()
        return user?.realname?.takeIf { it.isNotBlank() }
    }

    /**
     * 获取用户角色
     */
    @Cacheable(cacheNames = ["user.role"], key = "#username + ':' + (#oauthPlatform ?: '')")
    @Transactional(readOnly = true)
    override fun getRole(username: String, oauthPlatform: String?): String? {
        val platform = normalizePlatform(oauthPlatform)
        if (superadminUsername == username && platform == null) {
            return UserRole.SUPER_ADMIN.value
        }
        val user = findUser(username, platform)
        return if (user == null) {
            UserRole.DISABLED.value
        } else {
            user.role
        }
    }

    /**
     * 修改用户角色
     */
    @CacheEvict(cacheNames = ["user.role"], key = "#username + ':' + (#oauthPlatform ?: '')")
    @Transactional
    fun changeRole(username: String, oauthPlatform: String?, role: String?) {
        check(superadminUsername != username) {
            "超级管理员不支持该操作"
        }
        val platform = normalizePlatform(oauthPlatform)
        checkNotNull(findUser(username, platform)) {
            "用户不存在"
        }
        check(userMapper.updateUserRole(username, platform, role) > 0) {
            "用户角色修改失败"
        }
    }

    /**
     * 修改用户信息
     */
    @Transactional
    fun updateUser(username: String, oauthPlatform: String?, realname: String) {
        check(superadminUsername != username) {
            "超级管理员不支持该操作"
        }
        val platform = normalizePlatform(oauthPlatform)
        checkNotNull(findUser(username, platform)) {
            "用户不存在"
        }
        check(userMapper.updateUserRealname(username, platform, realname) > 0) {
            "用户信息修改失败"
        }
    }

    /**
     * 删除用户
     */
    @CacheEvict(cacheNames = ["user.role"], key = "#username + ':' + (#oauthPlatform ?: '')")
    @Transactional
    fun deleteUser(username: String, oauthPlatform: String? = null) {
        check(superadminUsername != username) {
            "超级管理员不支持该操作"
        }
        val platform = normalizePlatform(oauthPlatform)
        check(userMapper.deleteUserAccount(username, platform) > 0) {
            "用户删除失败"
        }
    }

    /**
     * 重置本地用户密码
     */
    @Transactional
    fun resetPassword(username: String, oauthPlatform: String?, password: String) {
        check(superadminUsername != username) {
            "超级管理员不支持该操作"
        }
        check(User.isLocalOAuthPlatform(oauthPlatform)) {
            "仅本地用户支持重置密码"
        }
        check(password.length >= 6) {
            "密码至少6位"
        }
        checkNotNull(findUser(username, null)) {
            "用户不存在"
        }
        val genSalt = WebMisc.nanoid()
        check(userMapper.updateUserPassword(username, null, securityService.encrypt(password, genSalt), genSalt) > 0) {
            "密码重置失败"
        }
    }

    private fun findUser(username: String, oauthPlatform: String?): User? {
        val platform = normalizePlatform(oauthPlatform)
        return userMapper.selectListByCondition(User::username eq username)
            .firstOrNull { normalizePlatform(it.oauthPlatform) == platform }
    }

    private fun normalizePlatform(oauthPlatform: String?): String? {
        if (User.isLocalOAuthPlatform(oauthPlatform)) {
            return null
        }
        return oauthPlatform?.trim()?.takeIf { it.isNotEmpty() }
    }
}
