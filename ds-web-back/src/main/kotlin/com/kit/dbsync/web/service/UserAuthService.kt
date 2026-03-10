package com.kit.dbsync.web.service

import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
import com.kit.dbsync.web.model.Resource
import com.kit.dbsync.web.model.ResourceMapper
import com.kit.dbsync.web.model.User
import com.kit.dbsync.web.model.UserMapper
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.chain.QueryChain
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.wrapper.whereWith
import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.util.Assert
import org.springframework.web.client.RestTemplate
import org.springframework.web.client.getForObject

@Service
class UserAuthService(
    private val securityService: SecurityService,
    private val userMapper: UserMapper,
    private val resourceMapper: ResourceMapper,
    private val oauthPlatformService: OAuthPlatformService,
    @param:Value($$"${db-sync.superadmin.username}") private val superadminUsername: String,
    @param:Value($$"${db-sync.superadmin.password}") private val superadminPassword: String
) {
    data class AuthResult(
        val accessToken: String,
        val user: User
    )

    private val superadminUser by lazy {
        User().apply {
            this.username = superadminUsername
            this.salt = WebMisc.nanoid()
            this.password = securityService.encrypt(superadminPassword, this.salt)
            this.role = UserRole.SUPER_ADMIN.value
        }
    }

    /**
     * 登录
     */
    @Transactional(readOnly = true)
    fun login(username: String, password: String): AuthResult {
        val user = checkNotNull(
            if (username == superadminUsername) {
                superadminUser
            } else {
                QueryChain<User>()
                    .whereWith {
                        User::username eq username
                    }.one()
            }
        ) {
            "用户名或密码错误"
        }
        Assert.hasText(password, "用户名或密码错误")
        check(!user.password.isNullOrBlank()) {
            "该用户不支持密码登录"
        }
        check(securityService.encrypt(password, user.salt) == user.password) {
            "用户名或密码错误"
        }
        check(!UserRole.DISABLED.isScoped(user.role)) {
            "该用户被禁用"
        }
        return AuthResult(securityService.login(username), user)
    }

    /**
     * OAuth登录
     */
    @Transactional
    fun oauthLogin(request: HttpServletRequest): AuthResult {
        val oAuthPlatform = oauthPlatformService.getOAuthPlatform()
        checkNotNull(oAuthPlatform) {
            "不支持OAuth登录"
        }
        val codeKey = oAuthPlatform.codeKey
        check(codeKey.isNotBlank()) {
            "不支持OAuth登录"
        }
        val code = request.getParameter(codeKey)
        if (securityService.isLogin()) {
            val username = securityService.getNowUsername()
            check(username != superadminUsername) {
                "超级管理员不支持该操作"
            }
            // 查询用户
            val user = userMapper.selectOneById(username)
            return AuthResult(username, user)
        }

        val restTemplate = RestTemplate()
        val oauthUser = oAuthPlatform.requestUserInfo(code, restTemplate)
        // 查询用户
        val user = QueryChain<User>()
            .whereWith {
                (User::oauthUserId eq oauthUser.id)
                    .or(User::username eq oauthUser.username)
            }.one() ?: User()
        val isNew = user.username.isNullOrBlank()
        user.apply {
            if (isNew) {

                this.username = if (oauthUser.username == superadminUsername) {
                    oauthUser.username + "_" + WebMisc.nanoid()
                } else oauthUser.username
            }
            this.realname = oauthUser.realname
            this.oauthUserId = oauthUser.id
            this.oauthToken = oauthUser.accessToken
            this.oauthPlatform = oAuthPlatform.platformName
            this.avatarId = uploadUserAvatar(restTemplate, oauthUser.avatarUrl, user.avatarId)
        }

        check((if (isNew) userMapper.insert(user) else userMapper.update(user)) > 0) {
            "用户保存失败"
        }
        return AuthResult(securityService.login(user.username!!), user)
    }


    /**
     * 上传用户头像
     */
    private fun uploadUserAvatar(restTemplate: RestTemplate, avatarUrl: String, avatarId: String? = null): String? {
        if (avatarUrl.isBlank()) {
            return avatarId
        }
        val res = restTemplate.getForObject<ByteArray>(avatarUrl)
        val id = WebMisc.globalId()
        val resource = Resource().apply {
            this.id = id
            this.res = res
            this.remark = "avatar"
        }
        if (avatarId != null) {
            resourceMapper.deleteById(avatarId)
        }
        check(resourceMapper.insert(resource) > 0)
        return id
    }

    /**
     * 修改当前用户密码
     */
    @Transactional
    fun changeCurrentUserPassword(oldPassword: String, newPassword: String) {
        val username = securityService.getNowUsername()
        check(username != superadminUsername) {
            "超级管理员不支持该操作"
        }
        val user = checkNotNull(
            QueryChain<User>()
                .whereWith {
                    User::username eq username
                }.one()
        ) {
            "用户不存在"
        }
        check(!user.password.isNullOrBlank()) {
            "该用户不支持密码登录"
        }
        check(securityService.encrypt(oldPassword, user.salt) == user.password) {
            "旧密码错误"
        }
        user.password = securityService.encrypt(newPassword, user.salt)
        check(userMapper.update(user) > 0) {
            "密码修改失败"
        }
    }


}