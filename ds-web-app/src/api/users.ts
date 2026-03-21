import type { User } from '@/store/user'
import { $axios } from '@/utils/init-axios'

export const usersApis = {
    async getList() {
        const res = await $axios.get<User[]>('/api/user/list')
        return res.data
    },

    createUser(user: Pick<User, 'username' | 'realname'> & { password: string; role?: string }) {
        return $axios.post<User>('/api/user', user)
    },

    changeRole(username: string, role: string) {
        return $axios.post<User>(`/api/user/change-role`, { username, role })
    },

    delete(username: string) {
        return $axios.delete(`/api/user/${username}`)
    },

    updateUser(username: string, realname: string) {
        return $axios.put<void>(`/api/user/${username}`, { realname })
    },

    changePassword(username: string, password: string) {
        return $axios.post<void>(`/api/change-password`, { username, password })
    },
}
