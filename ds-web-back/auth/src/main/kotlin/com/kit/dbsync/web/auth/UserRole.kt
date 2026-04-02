package com.kit.dbsync.web.auth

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