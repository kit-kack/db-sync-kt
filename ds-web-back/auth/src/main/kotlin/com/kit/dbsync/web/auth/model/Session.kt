package com.kit.dbsync.web.auth.model

import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper

/**
 * Sa-Token 会话持久化记录
 */
@Table("db_sync_session")
@Suppress("unused")
open class Session {
    @Id
    var sessionKey: String? = null

    var sessionValue: String? = null

    /**
     * 过期时间戳（毫秒），为空表示永不过期
     */
    var expireAt: Long? = null
}

@Mapper
interface SessionMapper : BaseMapper<Session>
