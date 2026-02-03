// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.api

import com.fasterxml.jackson.databind.json.JsonMapper
import com.kit.dbsync.web.configuration.UserVisit
import com.kit.dbsync.web.service.UserAuthService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.*

@RequestMapping("/api")
@Controller
class AuthApiController(
    private val userAuthService: UserAuthService
){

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
        return userAuthService.login(loginVo.username,loginVo.password)
    }

    data class ChangePasswordVo(
        val oldPassword: String,
        val newPassword: String
    )

    /**
     * 修改密码
     */
    @PostMapping("/change-password")
    @ResponseBody
    @UserVisit
    fun changePassword(@RequestBody changePasswordVo: ChangePasswordVo) {
        userAuthService.changeCurrentUserPassword(changePasswordVo.oldPassword,changePasswordVo.newPassword)
    }


    /**
     * 获取OAuth平台名称
     */
    @GetMapping("/oauth-platform")
    @ResponseBody
    fun getOAuthPlatform(): String?{
        return if(userAuthService.oAuthPlatform != null){
            userAuthService.oauthPlatformName
        }else  null
    }


    /**
     * OAuth跳转登录
     */
    @RequestMapping("/oauth")
    fun oauth(): String{
        val redirectUrl = userAuthService.oAuthPlatform?.redirectUrl
        check(!redirectUrl.isNullOrBlank()){
            "不支持OAuth登录"
        }
        return "redirect:$redirectUrl"
    }


    /**
     * OAuth回调
     */
    @RequestMapping("/oauth/callback")
    @Transactional
    fun oauthCallback(request: HttpServletRequest,model: Model): String {
        val codeKey = userAuthService.oAuthPlatform?.codeKey
        check(!codeKey.isNullOrBlank()){
            "不支持OAuth登录"
        }
        val code = request.getParameter(codeKey)
        val result = userAuthService.oauthLogin(code)
        model.addAttribute("token", result.accessToken)
        val jsonMapper = JsonMapper.builder()
            .build()
        model.addAttribute("user", jsonMapper.writeValueAsString(result.user))
        return "oauth-success"
    }



}