import type { User } from '@/store/user'
import { $axios } from '@/utils/init-axios'

export const inviteApis = {
    /**
     * 获取授权码对应的场景信息（仅展示，不消耗授权码）
     */
    async getInviteInfo(inviteCode: string) {
        return (await $axios.get<InviteSceneInfo>(`/api/invite/${inviteCode}`)).data
    },
    /**
     * 使用授权码
     */
    async useInviteCode(inviteCode: string) {
        return (await $axios.put<string | null>(`/api/invite/${inviteCode}`)).data
    },
    /**
     * 生成授权码
     *
     * canEdit 为 true 时，使用该授权码加入的用户可以保存场景配置；默认可以编辑但无法保存。
     */
    async generateInviteCode(params: {
        sceneId: string
        day: number
        count?: number
        canEdit?: boolean
    }) {
        const res = await $axios.post<InviteCode[]>('/api/invite/generate', params)
        return res.data
    },
    /**
     * 切换已授权用户的编辑保存权限
     */
    async updateInviteEditPermission(params: {
        sceneId: string
        username: string
        oauthPlatform?: string | null
        canEdit: boolean
    }) {
        await $axios.post(`/api/invite/edit-permission`, params)
    },
    /**
     * 删除授权码
     */
    async deleteInviteCode(inviteCode: string) {
        await $axios.delete(`/api/invite/${inviteCode}`)
    },

    /**
     * 删除用户授权
     */
    async deleteInvite(params: {
        sceneId: string
        userList: { username: string; oauthPlatform?: string | null }[]
    }) {
        await $axios.post(`/api/invite/delete`, params)
    },

    /**
     * 查询场景下的授权信息
     */
    async getInviteOverview(sceneId: string) {
        return (
            await $axios.get<{ inviteCodeList: InviteCode[]; userList: InviteUser[] }>(
                `/api/invite/list/${sceneId}`,
            )
        ).data
    },
}

interface InviteCode {
    /**
     * 授权码
     */
    inviteCode: string

    /**
     * 过期时间
     */
    expireTime: number | null

    /**
     * 剩余次数
     */
    remainCount: number | null

    /**
     * 使用该授权码加入的用户是否可编辑保存场景配置
     */
    canEdit: boolean | null
}

interface InviteUser {
    /**
     * 用户使用的授权码
     */
    inviteCode: string
    /**
     * 用户使用授权码的时间
     */
    createTime: number
    /**
     * 用户名
     */
    username: string
    /**
     * 登录方式（本地用户为 local）
     */
    oauthPlatform?: string | null
    /**
     * 是否允许该用户编辑保存场景配置
     */
    canEdit: boolean | null
    /**
     * 详细用户信息
     */
    user: User | null
}

export type { InviteCode, InviteUser }

interface InviteModuleInfo {
    domain: string
    name?: string | null
    desc?: string | null
}

interface InviteSceneInfo {
    sceneId: string
    sceneName?: string | null
    groupName?: string | null
    policy?: string | null
    canEdit: boolean
    valid: boolean
    invalidReason?: string | null
    authorized: boolean
    modules: InviteModuleInfo[]
}

export type { InviteModuleInfo, InviteSceneInfo }
