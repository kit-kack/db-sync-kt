import type { User } from '@/store/user'
import { $axios, APP_URL } from '@/utils/init-axios'

export interface OAuthPlatformVo {
    id: string
    platform: string
    iconId?: string | null
}

export const loginApis = {
    /**
     * 获取可用的OAuth平台列表
     */
    async getOAuthPlatforms() {
        const res = await $axios.get<OAuthPlatformVo[]>(
            '/api/oauth-platforms?appUrl=' + encodeURIComponent(APP_URL),
        )
        return res.data ?? []
    },

    /**
     * 获取全部已配置的OAuth平台目录（用于展示用户登录方式）
     */
    async getOAuthPlatformCatalog() {
        const res = await $axios.get<OAuthPlatformVo[]>('/api/oauth-platform-catalog')
        return res.data ?? []
    },

    /**
     * 使用已保存的登录凭证校验并获取当前用户信息，用于一键登录
     */
    async getCurrentUserWithToken(token: string) {
        const res = await fetch(`${APP_URL}/api/user/current`, {
            headers: { 'db-sync-token': token },
        })
        if (!res.ok) {
            const message = (await res.text().catch(() => '')).trim()
            const error = new Error(message || '登录状态已失效，请重新登录') as Error & {
                status?: number
            }
            error.status = res.status
            throw error
        }
        return (await res.json()) as User
    },

    /**
     * 登录
     */
    async login({ username, password }: { username: string; password: string }) {
        return (
            await $axios.post<{ accessToken: string; user: User }>('/api/login', {
                username,
                password,
            })
        ).data
    },
}
