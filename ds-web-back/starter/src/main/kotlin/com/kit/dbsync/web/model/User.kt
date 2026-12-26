// Created by kitkack on 2026/1/24.
package com.kit.dbsync.web.model

import com.fasterxml.jackson.annotation.JsonIgnore
import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Update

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

    companion object {
        const val LOCAL_OAUTH_PLATFORM = "local"

        fun isLocalOAuthPlatform(oauthPlatform: String?): Boolean {
            val platform = oauthPlatform?.trim()
            return platform.isNullOrEmpty() || platform.equals(LOCAL_OAUTH_PLATFORM, ignoreCase = true)
        }

        fun canonicalOAuthPlatform(oauthPlatform: String?): String {
            if (isLocalOAuthPlatform(oauthPlatform)) {
                return LOCAL_OAUTH_PLATFORM
            }
            return requireNotNull(oauthPlatform).trim()
        }
    }
}


@Mapper
interface UserMapper : BaseMapper<User> {
    @Update(
        """
        <script>
        update db_sync_user
        set realname = #{realname}
        where username = #{username}
        <choose>
            <when test="oauthPlatform != null and oauthPlatform != ''">and oauth_platform = #{oauthPlatform}</when>
            <otherwise>and (oauth_platform is null or oauth_platform = '' or oauth_platform = 'local')</otherwise>
        </choose>
        </script>
        """
    )
    fun updateUserRealname(
        @Param("username") username: String,
        @Param("oauthPlatform") oauthPlatform: String?,
        @Param("realname") realname: String,
    ): Int

    @Update(
        """
        <script>
        update db_sync_user
        set role = #{role}
        where username = #{username}
        <choose>
            <when test="oauthPlatform != null and oauthPlatform != ''">and oauth_platform = #{oauthPlatform}</when>
            <otherwise>and (oauth_platform is null or oauth_platform = '' or oauth_platform = 'local')</otherwise>
        </choose>
        </script>
        """
    )
    fun updateUserRole(
        @Param("username") username: String,
        @Param("oauthPlatform") oauthPlatform: String?,
        @Param("role") role: String?,
    ): Int

    @Update(
        """
        <script>
        update db_sync_user
        set password = #{password}, salt = #{salt}
        where username = #{username}
        <choose>
            <when test="oauthPlatform != null and oauthPlatform != ''">and oauth_platform = #{oauthPlatform}</when>
            <otherwise>and (oauth_platform is null or oauth_platform = '' or oauth_platform = 'local')</otherwise>
        </choose>
        </script>
        """
    )
    fun updateUserPassword(
        @Param("username") username: String,
        @Param("oauthPlatform") oauthPlatform: String?,
        @Param("password") password: String,
        @Param("salt") salt: String,
    ): Int

    @Delete(
        """
        <script>
        delete from db_sync_user
        where username = #{username}
        <choose>
            <when test="oauthPlatform != null and oauthPlatform != ''">and oauth_platform = #{oauthPlatform}</when>
            <otherwise>and (oauth_platform is null or oauth_platform = '' or oauth_platform = 'local')</otherwise>
        </choose>
        </script>
        """
    )
    fun deleteUserAccount(
        @Param("username") username: String,
        @Param("oauthPlatform") oauthPlatform: String?,
    ): Int

    @Update(
        """
        update db_sync_user
        set realname = #{realname},
            oauth_user_id = #{oauthUserId},
            oauth_token = #{oauthToken},
            avatar_url = #{avatarUrl}
        where username = #{username} and oauth_platform = #{oauthPlatform}
        """
    )
    fun updateOAuthUserProfile(
        @Param("username") username: String,
        @Param("oauthPlatform") oauthPlatform: String,
        @Param("realname") realname: String?,
        @Param("oauthUserId") oauthUserId: String?,
        @Param("oauthToken") oauthToken: String?,
        @Param("avatarUrl") avatarUrl: String?,
    ): Int
}
