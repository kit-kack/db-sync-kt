package com.kit.dbsync.web.service

import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.model.ConfJson
import com.kit.dbsync.web.model.Scene
import com.kit.dbsync.web.model.SceneMapper
import com.kit.dbsync.web.model.SceneVersion
import com.kit.dbsync.web.model.SceneVersionMapper
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.condition.and
import com.mybatisflex.kotlin.extensions.kproperty.eq
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 场景历史版本接口返回对象
 */
data class SceneVersionVo(
    val id: String?,
    val sceneId: String?,
    val versionNo: Int,
    val remark: String?,
    val operator: String?,
    val createTime: LocalDateTime?,
    val current: Boolean,
    val configuration: String?,
    val confMain: ConfJson? = null,
    val confTest: ConfJson? = null,
    val confDev: ConfJson? = null,
)

/**
 * 场景历史版本服务
 *
 * 版本快照在以下时机自动生成：
 * - 场景初始化、复制、导入；
 * - YAML 模式保存场景配置；
 * - 工作台保存主配置或测试/开发库连接配置；
 * - 恢复历史版本（恢复后生成一条新版本记录，保证历史可继续回退）。
 *
 * 与上一版本内容完全一致时不会重复生成版本。
 */
@Service
class SceneVersionService(
    private val sceneVersionMapper: SceneVersionMapper,
    private val sceneMapper: SceneMapper,
    private val configService: ConfigService,
    private val securityService: SecurityService,
    private val userService: UserService,
) {

    private data class SnapshotState(
        val configuration: String?,
        val confMain: ConfJson?,
        val confTest: ConfJson?,
        val confDev: ConfJson?,
        val testPwd: String?,
        val devPwd: String?,
    ) {
        fun sameAs(version: SceneVersion): Boolean {
            return configuration == version.configuration
                && sameConf(confMain, version.confMain)
                && sameConf(confTest, version.confTest)
                && sameConf(confDev, version.confDev)
                && testPwd == version.testPwd
                && devPwd == version.devPwd
        }

        private fun sameConf(a: ConfJson?, b: ConfJson?): Boolean {
            val left: ConfJson = a ?: emptyMap()
            val right: ConfJson = b ?: emptyMap()
            return left == right
        }
    }

    private fun currentUsername(): String {
        return runCatching { securityService.getNowUsername() }.getOrDefault("system")
    }

    private fun resolveOperatorName(operatorName: String?): String? {
        val loginName = operatorName?.trim().orEmpty()
        if (loginName.isEmpty()) {
            return null
        }
        if (loginName == "system") {
            return "系统"
        }
        return userService.getDisplayName(loginName) ?: "未知用户"
    }

    private fun readSnapshot(scene: Scene, sceneId: String): SnapshotState {
        return SnapshotState(
            configuration = scene.configuration,
            confMain = configService.getConfig(SceneConf.MAIN.key, sceneId)?.json,
            confTest = configService.getConfig(SceneConf.TEST.key, sceneId)?.json,
            confDev = configService.getConfig(SceneConf.DEV.key, sceneId)?.json,
            testPwd = scene.testPwd,
            devPwd = scene.devPwd,
        )
    }

    private fun isEmptyState(state: SnapshotState): Boolean {
        return state.configuration.isNullOrBlank()
            && state.confMain.isNullOrEmpty()
            && state.confTest.isNullOrEmpty()
            && state.confDev.isNullOrEmpty()
    }

    private fun latestVersion(sceneId: String): SceneVersion? {
        val maxVersionNo = sceneVersionMapper.selectMaxVersionNo(sceneId)
        if (maxVersionNo <= 0) {
            return null
        }
        return sceneVersionMapper.selectOneByCondition(
            (SceneVersion::sceneId eq sceneId) and (SceneVersion::versionNo eq maxVersionNo)
        )
    }

    /**
     * 生成场景当前状态快照；内容与上一版本一致或场景无配置时跳过
     */
    @Transactional
    fun recordSnapshot(sceneId: String, remark: String?, operator: String? = null): SceneVersion? {
        val scene = sceneMapper.selectOneById(sceneId) ?: return null
        val state = this.readSnapshot(scene, sceneId)
        if (this.isEmptyState(state)) {
            return null
        }
        val latest = this.latestVersion(sceneId)
        if (latest != null && state.sameAs(latest)) {
            return null
        }
        val version = SceneVersion().apply {
            id = WebMisc.globalId()
            this.sceneId = sceneId
            versionNo = sceneVersionMapper.selectMaxVersionNo(sceneId) + 1
            configuration = state.configuration
            confMain = state.confMain
            confTest = state.confTest
            confDev = state.confDev
            testPwd = state.testPwd
            devPwd = state.devPwd
            this.remark = remark
            operatorName = operator ?: this@SceneVersionService.currentUsername()
            createTime = LocalDateTime.now()
        }
        sceneVersionMapper.insert(version)
        return version
    }

    /**
     * 查询场景的历史版本列表（倒序）。
     * 对于历史版本功能上线前已存在的场景，首次查询时基于当前配置生成一条初始版本。
     */
    @Transactional
    fun listVersions(sceneId: String): List<SceneVersionVo> {
        var versions = this.queryVersions(sceneId)
        if (versions.isEmpty()) {
            val scene = sceneMapper.selectOneById(sceneId)
            if (scene != null && !scene.configuration.isNullOrBlank()) {
                this.recordSnapshot(sceneId, "初始版本")
                versions = this.queryVersions(sceneId)
            }
        }
        val maxVersionNo = versions.maxOfOrNull { it.versionNo ?: 0 } ?: 0
        return versions.map { it.toVo(current = it.versionNo == maxVersionNo, withConfiguration = false) }
    }

    private fun queryVersions(sceneId: String): List<SceneVersion> {
        return sceneVersionMapper.selectListByCondition(SceneVersion::sceneId eq sceneId)
            .sortedByDescending { it.versionNo ?: 0 }
    }

    /**
     * 查询历史版本详情（包含 YAML 配置）
     */
    @Transactional(readOnly = true)
    fun getVersion(sceneId: String, versionNo: Int): SceneVersionVo {
        val version = this.findVersion(sceneId, versionNo)
        val maxVersionNo = sceneVersionMapper.selectMaxVersionNo(sceneId)
        return version.toVo(current = versionNo == maxVersionNo, withConfiguration = true)
    }

    /**
     * 删除历史版本，当前最新版本不可删除
     */
    @Transactional
    fun deleteVersion(sceneId: String, versionNo: Int) {
        this.findVersion(sceneId, versionNo)
        val maxVersionNo = sceneVersionMapper.selectMaxVersionNo(sceneId)
        check(versionNo != maxVersionNo) {
            "当前版本不可删除"
        }
        sceneVersionMapper.deleteByCondition(
            (SceneVersion::sceneId eq sceneId) and (SceneVersion::versionNo eq versionNo)
        )
    }

    /**
     * 删除场景下的全部历史版本
     */
    @Transactional
    fun deleteAllOfScene(sceneId: String) {
        sceneVersionMapper.deleteByCondition(SceneVersion::sceneId eq sceneId)
    }

    private fun findVersion(sceneId: String, versionNo: Int): SceneVersion {
        return checkNotNull(
            sceneVersionMapper.selectOneByCondition(
                (SceneVersion::sceneId eq sceneId) and (SceneVersion::versionNo eq versionNo)
            )
        ) {
            "未找到版本 v$versionNo"
        }
    }

    private fun SceneVersion.toVo(current: Boolean, withConfiguration: Boolean): SceneVersionVo {
        return SceneVersionVo(
            id = id,
            sceneId = sceneId,
            versionNo = versionNo ?: 0,
            remark = remark,
            operator = this@SceneVersionService.resolveOperatorName(operatorName),
            createTime = createTime,
            current = current,
            configuration = if (withConfiguration) configuration else null,
            confMain = if (withConfiguration) confMain else null,
            confTest = if (withConfiguration) this@SceneVersionService.withoutPassword(confTest) else null,
            confDev = if (withConfiguration) this@SceneVersionService.withoutPassword(confDev) else null,
        )
    }

    private fun withoutPassword(conf: ConfJson?): ConfJson? {
        if (conf == null) return null
        return conf.filterKeys { it != "password" }
    }
}
