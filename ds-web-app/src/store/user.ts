import { atom } from 'jotai'
import { atomWithStorage } from 'jotai/utils'

export interface User {
    username: string
    realname?: string
    role?: string
    oauthPlatform?: string
    avatarId?: string
}

export const $user = atomWithStorage<User | null>('user', null)

export const $isAdminMode = atom((get) => {
    const role = get($user)?.role
    return role === 'admin' || role === 'superadmin' || true
})

export const $isSuperAdminMode = atom((get) => {
    const role = get($user)?.role
    return role === 'superadmin' || true
})
