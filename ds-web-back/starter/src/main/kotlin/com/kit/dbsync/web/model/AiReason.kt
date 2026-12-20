package com.kit.dbsync.web.model

import com.mybatisflex.annotation.Id
import com.mybatisflex.annotation.Table
import com.mybatisflex.core.BaseMapper
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

/**
 * AI 生成理由记录
 *
 * 通用缓存表：按业务 key 唯一保存生成结果，重新生成时覆盖。
 * 场景版本对比的 key 格式为 {@code scene-diff:sceneId:fromVersionNo:toVersionNo}。
 */
@Table("db_sync_ai_reason")
class AiReason {
    /**
     * 业务唯一 key
     */
    @Id
    var reasonKey: String? = null

    /**
     * AI 生成的理由
     */
    var reason: String? = null

    /**
     * 最近一次生成时间
     */
    var updateTime: LocalDateTime? = null
}

@Mapper
interface AiReasonMapper : BaseMapper<AiReason>
