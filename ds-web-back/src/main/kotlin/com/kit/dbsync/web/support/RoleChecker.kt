package com.kit.dbsync.web.support

import cn.dev33.satoken.stp.StpUtil
import com.kit.dbsync.web.service.UserService
import jakarta.annotation.PostConstruct
import org.springframework.stereotype.Service

@Service
class RoleChecker(private val userService: UserService) {

    @PostConstruct
    fun init() {
        RoleChecker.userService = userService
    }

    companion object {
        private lateinit var userService: UserService

        /**
         * 是否拥有角色
         */
        fun hasRoleForCurrentUser(role: UserRole): Boolean {
            val nowRole = userService.getRole(StpUtil.getLoginIdAsString())
            return role.isScoped(nowRole)
        }
    }
}

enum class UserRole(val value: String) {
    SUPER_ADMIN("superadmin"),
    ADMIN("admin"),
    DISABLED("disabled"),
    USER("user");


    /**
     * 是否在角色范围内
     */
    fun isScoped(role: String?): Boolean {
        if (role == DISABLED.value) {
            return this == DISABLED
        }
        return when (this) {
            SUPER_ADMIN -> role == SUPER_ADMIN.value
            ADMIN -> role == ADMIN.value || role == SUPER_ADMIN.value
            USER -> true
            DISABLED -> false
        }
    }


}