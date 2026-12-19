package com.kit.dbsync.core.diff

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.utils.Lookup

/**
 * 结构化差异采集器。
 *
 * 全局采集器按 meta 配置创建并挂载到 [ConfigFlyweight.attrs]，对比引擎在判定差异的位置
 * 通过 [DiffSupport] 取出并记录；各 SqlStorage 在 init(diffRecorder) 中获取该采集器，
 * 自行处理报告输出等逻辑；未挂载时对比流程行为与原来完全一致。
 */
interface DiffRecorder {
    /** 每张表、每类数据差异最多保留的明细行数（总数仍然精确） */
    val maxDetailRows: Int

    /** 单个字段值最大展示长度，超出截断 */
    val maxValueLength: Int

    fun recordStructure(tableName: String, diff: TableStructureDiff)

    fun recordData(tableName: String, diff: TableDataDiff)

    fun recordObject(diff: ObjectDiff)

    fun recordCustomHandled(tableName: String, phase: String, interceptor: String)

    /** 构建当前运行的差异报告 */
    fun buildReport(scene: DiffSceneInfo, config: DiffRunConfig, generatedAt: String): DiffReport

    /** 按当前运行配置生成完整差异报告并序列化为 JSON */
    fun buildReportJson(configFlyweight: ConfigFlyweight): String
}

object DiffSupport {
    /** 挂在 [ConfigFlyweight.attrs] 上的采集器 key */
    val RECORDER: Lookup<ConfigFlyweight, DiffRecorder> = Lookup("diff-recorder")
}

/** 取出当前运行挂载的差异采集器；未挂载返回 null */
fun ConfigFlyweight.diffRecorderOrNull(): DiffRecorder? = this.attrs[DiffSupport.RECORDER]
