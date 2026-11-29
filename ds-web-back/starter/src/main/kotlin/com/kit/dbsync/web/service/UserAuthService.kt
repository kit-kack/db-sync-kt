package com.kit.dbsync.web.service

import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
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

@Service
class UserAuthService(
    private val securityService: SecurityService,
    private val userMapper: UserMapper,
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
        val appUrlKey = resolveRequestAppUrlKey(request)
        val oAuthPlatform = oauthPlatformService.getOAuthPlatform(appUrlKey)
        check(oAuthPlatform.isValid()) {
            "OAuth 登录不可用：当前回调地址 $appUrlKey 未登记在 OAuth 回调地址列表中，请先在「OAuth 认证」配置里补充该回调地址"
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
        // 只保存头像地址：已有头像地址的用户不再被平台地址覆盖
        val hasAvatar = !user.avatarUrl.isNullOrBlank()
        user.apply {
            if (isNew) {

                this.username = if (oauthUser.username == superadminUsername) {
                    oauthUser.username + "_" + WebMisc.nanoid()
                } else oauthUser.username
            }
            this.realname = oauthUser.realname
            this.oauthUserId = oauthUser.id
            this.oauthToken = oauthUser.accessToken
            this.oauthPlatform = oAuthPlatform.oAuthParam.platform
            if (!hasAvatar) {
                this.avatarUrl = oauthUser.avatarUrl.trim().takeIf { it.isNotEmpty() && it != "null" }
            }
        }

        check((if (isNew) userMapper.insert(user) else userMapper.update(user)) > 0) {
            "用户保存失败"
        }
        return AuthResult(securityService.login(user.username!!), user)
    }


    /**
     * 修改用户密码
     */
    @Transactional
    fun changePassword(username: String, password: String) {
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
        user.password = securityService.encrypt(password, user.salt)
        check(userMapper.update(user) > 0) {
            "密码修改失败"
        }
    }


}