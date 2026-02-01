// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.api

import cn.dev33.satoken.annotation.SaIgnore
import cn.dev33.satoken.stp.StpUtil
import cn.dev33.satoken.stp.parameter.SaLoginParameter
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kit.dbsync.web.configuration.UserVisit
import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.WebMisc
import com.kit.dbsync.web.support.oauth.OAuthPlatform
import com.mybatisflex.kotlin.extensions.chain.QueryChain
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.wrapper.whereWith
import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.beans.factory.getBean
import org.springframework.context.ApplicationContext
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import org.springframework.ui.Model
import org.springframework.util.Assert
import org.springframework.web.bind.annotation.*
import org.springframework.web.client.RestTemplate
import org.springframework.web.client.getForObject

@RequestMapping("/api")
@Controller
class AuthApiController(
    private val userMapper: UserMapper,
    private val resourceMapper: ResourceMapper,
    private val applicationContext: ApplicationContext,
    @param:Value($$"${db-sync.oauth.platform: }") private val oauthPlatformName: String
){

    data class LoginVo(
        val username: String,
        val password: String
    )

    @PostMapping("/login")
    @ResponseBody
    fun login(@RequestBody loginVo: LoginVo): AuthResult {
        val (username,password) = loginVo
        val user = checkNotNull(
            QueryChain<User>()
                .whereWith {
                    User::username eq username
                }.one()
        ){
            "用户名或密码错误"
        }
        Assert.hasText(password, "用户名或密码错误")
        check(!user.password.isNullOrBlank()){
            "该用户不支持密码登录"
        }
        check(WebMisc.encrypt(password,user.salt) == user.password){
            "用户名或密码错误"
        }
        check(!UserRole.DISABLED.isScoped(user)){
            "该用户被禁用"
        }

        StpUtil.login(username,SaLoginParameter()
            .setExtra("role", user.role ?: "user"))
        return AuthResult(StpUtil.getTokenValue(), user)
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
        val user = checkNotNull(
            QueryChain<User>()
                .whereWith {
                    User::username eq StpUtil.getLoginIdAsString()
                }.one()
        ) {
            "用户不存在"
        }
        check(!user.password.isNullOrBlank()) {
            "该用户不支持密码登录"
        }
        check(WebMisc.encrypt(changePasswordVo.oldPassword,user.salt) == user.password) {
            "旧密码错误"
        }
        user.password = WebMisc.encrypt(changePasswordVo.newPassword,user.salt)
        check(userMapper.update(user) > 0) {
            "密码修改失败"
        }
    }


    private val oAuthPlatform: OAuthPlatform? by lazy {
        if(oauthPlatformName.isNotBlank()){
            try{
                applicationContext.getBean<OAuthPlatform>("oauth:${oauthPlatformName.lowercase()}")
            }catch (_: Exception){
                null
            }
        }else{
            null
        }

    }

    @GetMapping("/oauth-platform")
    @ResponseBody
    fun getOAuthPlatform(): String?{
        return if(oAuthPlatform != null){
            oauthPlatformName
        }else  null
    }


    @RequestMapping("/oauth")
    fun oauth(): String{
        val redirectUrl = oAuthPlatform?.redirectUrl
        check(!redirectUrl.isNullOrBlank()){
            "不支持OAuth登录"
        }
        return "redirect:$redirectUrl"
    }


    @RequestMapping("/oauth/callback")
    @Transactional
    @SaIgnore
    fun oauthCallback(request: HttpServletRequest,model: Model): String {
        if(StpUtil.isLogin()){
            // 查询用户
            val user = userMapper.selectOneById(StpUtil.getLoginIdAsString())
            model.addAttribute("token", StpUtil.getTokenValue())
            val jsonMapper = JsonMapper.builder()
                .build()
            model.addAttribute("user", jsonMapper.writeValueAsString(user))
            return "oauth-success"
        }
        val codeKey = oAuthPlatform?.codeKey
        check(!codeKey.isNullOrBlank()){
            "不支持OAuth登录"
        }
        val restTemplate = RestTemplate()
        val oauthUser = oAuthPlatform!!.requestUserInfo(request.getParameter(codeKey), restTemplate)
        // 查询用户
        val user = QueryChain<User>()
            .whereWith {
                (User::oauthUserId eq oauthUser.id)
                    .or(User::username eq oauthUser.username)
            }.one() ?: User()
        val isNew = user.username.isNullOrBlank()
        user.apply {
            if(isNew){
                this.username = oauthUser.username
            }
            this.realname = oauthUser.realname
            this.oauthUserId = oauthUser.id
            this.oauthToken = oauthUser.accessToken
            this.oauthPlatform = oauthPlatformName
            this.avatarId = uploadUserAvatar(restTemplate,oauthUser.avatarUrl, user.avatarId)
        }

        check((if(isNew) userMapper.insert(user) else userMapper.update(user)) > 0){
            "用户保存失败"
        }
        StpUtil.login(user.username, SaLoginParameter()
            .setExtra("role", user.role ?: "user"))
        model.addAttribute("token", StpUtil.getTokenValue())
        val jsonMapper = JsonMapper.builder()
            .build()
        model.addAttribute("user", jsonMapper.writeValueAsString(user))
        return "oauth-success"
    }


    private fun uploadUserAvatar(restTemplate: RestTemplate,avatarUrl: String,avatarId: String? = null):  String?{
        if(avatarUrl.isBlank()){
            return avatarId
        }
        val res = restTemplate.getForObject<ByteArray>(avatarUrl)
        val id = WebMisc.globalId()
        val resource = Resource().apply {
            this.id = id
            this.res = res
            this.remark = "avatar"
        }
        if(avatarId != null){
            resourceMapper.deleteById(avatarId)
        }
        check(resourceMapper.insert(resource) > 0)
        return id
    }
}

data class AuthResult(
    val accessToken: String,
    val user: User
)