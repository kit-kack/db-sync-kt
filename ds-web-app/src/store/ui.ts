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

const defaultUiSetting: UISetting = {
    theme: 'auto',
    animation: true,
    preferSceneMode: SceneMode.VISUAL,
}

let nowUiSetting: UISetting & { load: boolean } = { ...defaultUiSetting, load: false }

const $innerUiSetting = atomWithStorage<UISetting>('uiSetting', defaultUiSetting)

export const $uiSetting = atom<UISetting, UISetting[], void>(
    (get) => get($innerUiSetting),
    (get, set, args) => {
        set($innerUiSetting, args)
        nowUiSetting = Object.assign({}, nowUiSetting, args)
    },
)

export function getStoredUiSetting(): UISetting {
    if (nowUiSetting.load) {
        return nowUiSetting
    }
    try {
        const stored = localStorage.getItem('uiSetting')

        if (stored) {
            nowUiSetting = Object.assign({}, { ...defaultUiSetting, ...JSON.parse(stored) })
        }
    } catch {
        // 忽略解析失败，使用默认配置
    } finally {
        nowUiSetting.load = true
    }
    return nowUiSetting
}

export const $theme = atom((get) => {
    const theme = get($uiSetting).theme
    if (theme === 'auto') {
        return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
    }
    return theme
})
