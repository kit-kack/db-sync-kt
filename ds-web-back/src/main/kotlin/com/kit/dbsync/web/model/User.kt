// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.model

import com.fasterxml.jackson.annotation.JsonIgnore
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper

@Table("db_sync_user")
open class User {
    @Id
    var username: String? = null
    var realname: String? = null
    @JsonIgnore
    var password: String? = null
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


    fun isScoped(user: User): Boolean {
        if(user.role === DISABLED.value){
            return this === DISABLED
        }
        if(user.role.isNullOrBlank()){
            return this === USER
        }
        return this.value === user.role
    }
}


@Mapper
interface UserMapper : BaseMapper<User>