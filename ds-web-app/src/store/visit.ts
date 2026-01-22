import { atom } from 'jotai'

export const $visitMode = atom('')

export const $isAdminMode = atom((get) => get($visitMode) === 'admin')
