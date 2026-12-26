package com.kit.dbsync.web.service

import com.kit.dbsync.web.api.INVITE_ATTRS_USER
import com.kit.dbsync.web.auth.SecurityService
import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.condition.and
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.kproperty.`in`
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class InviteService(
    private val securityService: SecurityService,
    private val inviteMapper: InviteMapper,
    private val inviteCodeMapper: InviteCodeMapper,
    private val userMapper: UserMapper,
    private val sceneMapper: SceneMapper,
    private val moduleService: ModuleService
) {

    /**
     * 授权码对应的场景信息（不消耗授权码）
     */
    data class InviteModuleInfo(
        val domain: String,
        val name: String?,
        val desc: String?
    )

    data class InviteSceneInfo(
        val sceneId: String,
        val sceneName: String?,
        val groupName: String?,
        val policy: String?,
        val canEdit: Boolean,
        val valid: Boolean,
        val invalidReason: String?,
        val authorized: Boolean,
        val modules: List<InviteModuleInfo>
    )

    /**
     * 查询授权码对应的场景信息，仅用于展示，不会消耗授权码
     */
    @Transactional(readOnly = true)
    fun getInviteInfo(inviteCode: String): InviteSceneInfo {
        val inviteCodeEntity = checkNotNull(
            inviteCodeMapper.selectOneByCondition(InviteCode::inviteCode eq inviteCode)
        ) {
            "无效授权码"
        }
        val scene = checkNotNull(sceneMapper.selectOneById(inviteCodeEntity.sceneId)) {
            "场景不存在"
        }
        val invalidReason = when {
            inviteCodeEntity.remainCount != null && inviteCodeEntity.remainCount!! <= 0 ->
                "授权码使用次数已用完"

            inviteCodeEntity.expireTime != null &&
                    inviteCodeEntity.expireTime!!.isBefore(LocalDateTime.now()) ->
                "授权码已过期"

            else -> null
        }
        val currentUsername = securityService.getNowUsername()
        val currentOAuthPlatform = User.canonicalOAuthPlatform(securityService.getNowOAuthPlatform())
        val authorized = inviteMapper.selectOneByCondition(
            (Invite::sceneId eq scene.id!!) and (Invite::username eq currentUsername) and
                    (Invite::oauthPlatform eq currentOAuthPlatform)
        ) != null
        val modules = moduleService.listAllOfScene(scene.id!!).map { module ->
            InviteModuleInfo(
                domain = module.domain,
                name = module.name,
                desc = module.desc
            )
        }
        return InviteSceneInfo(
            sceneId = scene.id!!,
            sceneName = scene.name,
            groupName = scene.groupName,
            policy = scene.policy,
            canEdit = inviteCodeEntity.canEdit ?: false,
            valid = invalidReason == null,
            invalidReason = invalidReason,
            authorized = authorized,
            modules = modules
        )
    }

    /**
     * 使用授权码
     */
    @Transactional
    fun useInviteCode(inviteCode: String): String? {
        // 判断授权码是否存在
        val inviteCodeEntity = inviteCodeMapper.selectOneByCondition(InviteCode::inviteCode eq inviteCode)
        check(inviteCodeEntity != null && inviteCodeEntity.ensureValid()) {
            "无效授权码"
        }

        val currentUsername = securityService.getNowUsername()
        val currentOAuthPlatform = User.canonicalOAuthPlatform(securityService.getNowOAuthPlatform())

        val inviteEntity = inviteMapper.selectOneByCondition(
            (Invite::sceneId eq inviteCodeEntity.sceneId)
                    and (Invite::username eq currentUsername)
                    and (Invite::oauthPlatform eq currentOAuthPlatform)
        )
        if (inviteEntity == null) {
            // 添加授权
            val newInvite = Invite().apply {
                this.inviteCode = inviteCode
                this.sceneId = inviteCodeEntity.sceneId
                this.username = currentUsername
                this.oauthPlatform = currentOAuthPlatform
                this.inviteRole = inviteCodeEntity.inviteRole
                // 编辑保存权限由授权码携带，落地到授权记录上，后续管理员可在已授权用户中单独切换
                this.canEdit = inviteCodeEntity.canEdit ?: false
                this.createTime = LocalDateTime.now()
            }
            check(inviteMapper.insert(newInvite) > 0) {
                "添加授权失败"
            }
            // 减少剩余次数
            if (inviteCodeEntity.remainCount != null) {
                inviteCodeEntity.remainCount = inviteCodeEntity.remainCount!! - 1
                inviteCodeMapper.update(inviteCodeEntity)
            }
            return newInvite.sceneId
        }
        return null
    }

    /**
     * 生成授权码
     *
     * @param canEdit 是否允许使用该授权码加入的用户编辑保存场景配置（不传视为仅可查看）
     */
    @Transactional
    fun generateInviteCode(sceneId: String, inviteRole: String?, days: Long?, count: Int?, canEdit: Boolean?): InviteCode {
        checkNotNull(sceneMapper.selectOneById(sceneId)) {
            "场景不存在"
        }
        // 生成唯一的授权码
        var inviteCode: String
        do {
            inviteCode = WebMisc.nanoid()
        } while (inviteCodeMapper.selectOneByCondition(InviteCode::inviteCode eq inviteCode) != null)

        val inviteCodeEntity = InviteCode().apply {
            this.inviteCode = inviteCode
            this.sceneId = sceneId
            this.inviteRole = inviteRole
            this.canEdit = canEdit ?: false
            this.expireTime = if (days != null) LocalDateTime.now().plusDays(days) else null
            this.remainCount = count
        }

        check(inviteCodeMapper.insert(inviteCodeEntity) > 0) {
            "授权码生成失败"
        }
        return inviteCodeEntity
    }


    data class SceneInviteResult(
        val inviteCodeList: List<InviteCode>,
        val userList: List<Invite>
    )

    /**
     * 获取场景下所有授权码及下属用户
     */
    @Transactional(readOnly = true)
    fun listInviteCodesByScene(sceneId: String): SceneInviteResult {
        // 查询指定场景的所有授权码
        val inviteCodes = inviteCodeMapper.selectListByCondition(InviteCode::sceneId eq sceneId)
        val invites = inviteMapper.selectListByCondition(Invite::sceneId eq sceneId)

        // 获取所有用户信息用于关联查询（用户名 + 登录方式精确匹配）
        val userNameSet = invites.map { it.username!! }.toSet()
        val allUsers = if (userNameSet.isNotEmpty()) {
            userMapper.selectListByCondition(User::username `in` userNameSet)
                .associateBy { it.username!! to User.canonicalOAuthPlatform(it.oauthPlatform) }
        } else {
            emptyMap()
        }
        invites.forEach { invite ->
            allUsers[invite.username!! to User.canonicalOAuthPlatform(invite.oauthPlatform)]?.let {
                invite.attrs[INVITE_ATTRS_USER] = it
            }
        }
        return SceneInviteResult(inviteCodes, invites)
    }

    /**
     * 删除授权码
     */
    @Transactional
    fun deleteInviteCode(inviteCode: String) {
        check(inviteCodeMapper.deleteById(inviteCode) > 0) { "授权码删除失败" }
    }


    /**
     * 批量移除用户授权码
     */
    @Transactional
    fun deleteInviteCodes(sceneId: String, userList: List<Pair<String, String?>>) {
        var deletedCount = 0
        userList.forEach { (username, oauthPlatform) ->
            deletedCount += inviteMapper.deleteByCondition(
                (Invite::sceneId eq sceneId)
                        and (Invite::username eq username)
                        and (Invite::oauthPlatform eq User.canonicalOAuthPlatform(oauthPlatform))
            )
        }
        check(deletedCount > 0) { "删除失败" }
    }

    /**
     * 切换已授权用户的编辑保存权限
     *
     * 关闭后该用户仍可查看场景，但无法保存场景配置。
     */
    @Transactional
    fun updateInviteEditPermission(
        sceneId: String,
        username: String,
        oauthPlatform: String?,
        canEdit: Boolean,
    ) {
        checkNotNull(sceneMapper.selectOneById(sceneId)) { "场景不存在" }
        val invite = checkNotNull(
            inviteMapper.selectOneByCondition(
                (Invite::sceneId eq sceneId) and (Invite::username eq username) and
                        (Invite::oauthPlatform eq User.canonicalOAuthPlatform(oauthPlatform))
            )
        ) { "未找到该用户在当前场景的授权记录" }
        if (invite.canEdit == canEdit) {
            return
        }
        invite.canEdit = canEdit
        inviteMapper.update(invite)
    }
}
