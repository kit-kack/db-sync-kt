import { atom } from 'jotai'
import { atomWithStorage } from 'jotai/utils'

export interface User {
    username: string
    realname?: string
    role?: string
    oauthPlatform?: string
    avatarId?: string
}

export const $visitMode = atom('')

export const $isAdminMode = atom((get) => get($visitMode) === 'admin')

export const $user = atomWithStorage<User | null>('user', null)
