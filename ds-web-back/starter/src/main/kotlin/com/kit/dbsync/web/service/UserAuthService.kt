package com.kit.dbsync.web.service

import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserRole
import com.kit.dbsync.web.model.User
import com.kit.dbsync.web.model.UserMapper
import com.kit.dbsync.web.support.WebMisc
import com.kit.dbsync.web.support.oauth.OAuthClient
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
    private val oauthService: OAuthService,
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
                    }.list()
                    .firstOrNull { User.isLocalOAuthPlatform(it.oauthPlatform) }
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
        return AuthResult(securityService.login(username, null), user)
    }

    /**
     * OAuth登录
     */
    @Transactional
    fun oauthLogin(request: HttpServletRequest): AuthResult {
        val appUrlKey = resolveRequestAppUrlKey(request)
        val oauthConfig = checkNotNull(oauthService.getOAuthConfigByState(request.getParameter("state"), appUrlKey)) {
            "OAuth 登录不可用：登录状态已失效，或当前回调地址 $appUrlKey 未登记在 OAuth 回调地址列表中，请重新发起登录"
        }
        if (securityService.isLogin()) {
            val username = securityService.getNowUsername()
            val currentOAuthPlatform = securityService.getNowOAuthPlatform()
            check(username != superadminUsername) {
                "超级管理员不支持该操作"
            }
            // 查询用户
            val user = QueryChain<User>()
                .whereWith {
                    User::username eq username
                }.list()
                .firstOrNull { sameOAuthPlatform(it.oauthPlatform, currentOAuthPlatform) }
            checkNotNull(user) {
                "用户不存在"
            }
            return AuthResult(securityService.getNowToken(), user)
        }

        val code = request.getParameter("code")
        check(!code.isNullOrBlank()) {
            "OAuth 授权码无效"
        }
        val restTemplate = RestTemplate()
        val oauthUser = OAuthClient(oauthConfig).requestUserInfo(code, restTemplate)
        // 查询用户
        val platformUsers = QueryChain<User>()
            .whereWith {
                User::oauthPlatform eq oauthConfig.id
            }.list()
        val user = platformUsers.firstOrNull { it.oauthUserId == oauthUser.id }
            ?: platformUsers.firstOrNull { it.username == oauthUser.username }
            ?: User()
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
            this.oauthPlatform = oauthConfig.id
            if (!hasAvatar) {
                this.avatarUrl = oauthUser.avatarUrl.trim().takeIf { it.isNotEmpty() && it != "null" }
            }
        }

        if (isNew) {
            check(userMapper.insert(user) > 0) {
                "用户保存失败"
            }
        } else {
            userMapper.updateOAuthUserProfile(
                username = user.username!!,
                oauthPlatform = oauthConfig.id,
                realname = user.realname,
                oauthUserId = user.oauthUserId,
                oauthToken = user.oauthToken,
                avatarUrl = user.avatarUrl,
            )
        }
        return AuthResult(securityService.login(user.username!!, oauthConfig.id), user)
    }


    /**
     * 修改用户密码
     */
    @Transactional
    fun changePassword(username: String, password: String) {
        check(User.isLocalOAuthPlatform(securityService.getNowOAuthPlatform())) {
            "该用户不支持密码登录"
        }
        val user = checkNotNull(
                QueryChain<User>()
                    .whereWith {
                        User::username eq username
                    }.list()
                    .firstOrNull { User.isLocalOAuthPlatform(it.oauthPlatform) }
        ) {
            "用户不存在"
        }
        check(!user.password.isNullOrBlank()) {
            "该用户不支持密码登录"
        }
        val salt = user.salt ?: WebMisc.nanoid()
        val encryptedPassword = securityService.encrypt(password, salt)
        check(
            userMapper.updateUserPassword(
                username = username,
                oauthPlatform = null,
                password = encryptedPassword,
                salt = salt,
            ) > 0
        ) {
            "密码修改失败"
        }
    }

    private fun sameOAuthPlatform(left: String?, right: String?): Boolean {
        fun normalize(value: String?): String? {
            if (User.isLocalOAuthPlatform(value)) {
                return null
            }
            return value?.trim()?.takeIf { it.isNotEmpty() }
        }
        return normalize(left) == normalize(right)
    }


}
