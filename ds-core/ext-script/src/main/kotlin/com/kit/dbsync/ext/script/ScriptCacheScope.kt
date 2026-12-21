package com.kit.dbsync.ext.script

/**
 * 脚本编译缓存级别
 */
enum class ScriptCacheScope {
    /** 缓存仅属于当前 ScriptManager 实例 */
    INSTANCE,

    /** 缓存由所有 ScriptManager 实例共享 */
    GLOBAL,

    /** 不使用缓存，每次执行重新编译 */
    ONCE
}
