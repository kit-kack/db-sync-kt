// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.model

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
    var avatarUrl: String? = null
}


@Mapper
interface UserMapper : BaseMapper<User>