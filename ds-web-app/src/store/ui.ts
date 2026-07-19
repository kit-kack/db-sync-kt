import { atom } from 'jotai'
import { atomWithStorage } from 'jotai/utils'
import type { ReactNode } from 'react'
import { SceneMode } from './scene'

export const $statisticsUi = atom<null | ReactNode>(null)

interface UISetting {
    theme: 'auto' | 'light' | 'dark'
    animation: boolean
    preferSceneMode: SceneMode
}

export const $uiSetting = atomWithStorage<UISetting>('uiSetting', {
    theme: 'auto',
    animation: true,
    preferSceneMode: SceneMode.VISUAL,
})

export const $theme = atom((get) => {
    const theme = get($uiSetting).theme
    if (theme === 'auto') {
        return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
    }
    return theme
})
