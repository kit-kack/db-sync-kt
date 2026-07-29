import type { User } from '@/store/user'
import { $axios, APP_URL } from '@/utils/init-axios'

export const loginApis = {
    /**
     * 获取OAuth平台
     */
    async getOAuthPlatform() {
        return (await $axios.get<string | null>('/api/oauth-platform?appUrl=' + APP_URL)).data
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
