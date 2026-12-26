// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.api

import com.fasterxml.jackson.databind.json.JsonMapper
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.auth.UserVisit
import com.kit.dbsync.web.service.DEFAULT_APP_URL
import com.kit.dbsync.web.service.OAuthService
import com.kit.dbsync.web.service.UserAuthService
import com.kit.dbsync.web.service.normalizeAppUrlKey
import com.kit.dbsync.web.support.oauth.OAuthClient
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.*

@RequestMapping("/api")
@Controller
class AuthApiController(
    private val userAuthService: UserAuthService,
    private val securityService: SecurityService,
    private val oauthService: OAuthService
) {

    data class LoginVo(
        val username: String,
        val password: String
    )

    /**
     * 本地用户密码登录
     */
    @PostMapping("/login")
    @ResponseBody
    fun login(@RequestBody loginVo: LoginVo): UserAuthService.AuthResult {
        return userAuthService.login(loginVo.username, loginVo.password)
    }

    data class ChangePasswordVo(
        val password: String
    )

    /**
     * 修改密码
     */
    @PostMapping("/change-password")
    @ResponseBody
    @UserVisit
    fun changePassword(@RequestBody changePasswordVo: ChangePasswordVo) {
        userAuthService.changePassword(securityService.getNowUsername(), changePasswordVo.password)
    }


    /**
     * 获取可用的 OAuth 平台列表
     */
    @GetMapping("/oauth-platforms")
    @ResponseBody
    fun getOAuthPlatforms(appUrl: String?): List<OAuthService.OAuthPlatformVo> {
        return oauthService.getOAuthPlatforms(appUrl ?: DEFAULT_APP_URL)
    }

    /**
     * 获取全部已配置的 OAuth 平台目录（用于展示用户登录方式）
     */
    @GetMapping("/oauth-platform-catalog")
    @ResponseBody
    fun getOAuthPlatformCatalog(): List<OAuthService.OAuthPlatformVo> {
        return oauthService.getOAuthPlatformCatalog()
    }


    /**
     * OAuth跳转登录
     */
    @RequestMapping("/oauth")
    fun oauth(appUrl: String?, platformId: String?): String {
        val appUrlKey = normalizeAppUrlKey(appUrl ?: DEFAULT_APP_URL)
        val requestedPlatformId = platformId?.trim().orEmpty()
        val oauthConfig = oauthService.getOAuthConfig(requestedPlatformId, appUrlKey)
        val redirectUrl = oauthConfig?.let {
            OAuthClient(it, oauthService.createState(it.id)).redirectUrl
        }
        check(!redirectUrl.isNullOrBlank()) {
            val platforms = oauthService.getOAuthConfigs(appUrlKey)
            when {
                platforms.isEmpty() && appUrlKey != DEFAULT_APP_URL ->
                    "OAuth 登录不可用：当前访问地址 $appUrlKey 未登记在 OAuth 回调地址列表中，请先在「OAuth 认证」配置里补充该回调地址"
                platforms.isEmpty() ->
                    "OAuth 登录不可用：未配置 OAuth 认证"
                requestedPlatformId.isEmpty() ->
                    "OAuth 登录不可用：请指定 OAuth 平台"
                platforms.none { it.id == requestedPlatformId } ->
                    "OAuth 登录不可用：未找到指定的 OAuth 平台"
                else ->
                    "OAuth 登录不可用：请检查 OAuth 平台配置"
            }
        }
        return "redirect:$redirectUrl"
    }


    /**
     * OAuth回调
     */
    @RequestMapping("/oauth/callback")
    fun oauthCallback(request: HttpServletRequest, model: Model): String {
        val result = userAuthService.oauthLogin(request)
        model.addAttribute("token", result.accessToken)
        val jsonMapper = JsonMapper.builder()
            .build()
        model.addAttribute("user", jsonMapper.writeValueAsString(result.user))
        return "oauth-success"
    }


}
