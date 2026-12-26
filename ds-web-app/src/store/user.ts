import { atom } from 'jotai'
import { atomWithStorage } from 'jotai/utils'
import { usersApis } from '@/api/users'
import { isLocalOAuthPlatform } from '@/utils/oauth'

export interface User {
    username: string
    realname?: string
    role?: string
    oauthPlatform?: string
    avatarUrl?: string
}

export const $user = atomWithStorage<User | null>('user', null)

export const $isAdminMode = atom((get) => {
    const role = get($user)?.role
    return role === 'admin' || role === 'superadmin'
})

export const $isSuperAdminMode = atom((get) => {
    const role = get($user)?.role
    return role === 'superadmin'
})

export const $isLocalUser = atom((get) => {
    const user = get($user)
    if (!user) return false
    return (
        isLocalOAuthPlatform(user.oauthPlatform) &&
        user.role != 'admin' &&
        user.role != 'superadmin'
    )
})

/**
 * 修改当前登录用户密码
 */
export function changePassword(password: string) {
    return usersApis.changePassword(password)
}
