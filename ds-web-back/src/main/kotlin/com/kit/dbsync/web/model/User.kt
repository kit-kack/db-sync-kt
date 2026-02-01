// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.model

import cn.dev33.satoken.stp.StpUtil
import com.fasterxml.jackson.annotation.JsonIgnore
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper

@Table("db_sync_user")
open class User : AbstractAttrs<User>() {
    @Id
    var username: String? = null
    var realname: String? = null
    @JsonIgnore
    var password: String? = null
    @JsonIgnore
    var salt: String? = null
    var role: String? = null
    @JsonIgnore
    var oauthUserId: String? = null
    @JsonIgnore
    var oauthToken: String? = null
    var oauthPlatform: String? = null
    var avatarId: String? = null
}


enum class UserRole(val value: String){
    SUPER_ADMIN("super_admin"),
    ADMIN("admin"),
    DISABLED("disabled"),
    USER("user");




    fun isScoped(role: Any?): Boolean {
        if(role == DISABLED.value){
            return this == DISABLED
        }
        return when(this){
            SUPER_ADMIN -> role == SUPER_ADMIN.value
            ADMIN -> role == ADMIN.value || role == SUPER_ADMIN.value
            USER -> true
            DISABLED -> false
        }
    }

    fun isScoped(user: User) = this.isScoped(user.role)

    fun isCurrentUserScoped(): Boolean{
        return this.isScoped(StpUtil.getExtra("role"))
    }
}


@Mapper
interface UserMapper : BaseMapper<User>