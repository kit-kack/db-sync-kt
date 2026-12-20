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
    preferSceneMode: SceneMode.WORKBENCH,
}

/** 兼容历史本地配置：已移除的 visual 模式统一回落到配置工作台 */
function normalizeUiSetting(setting: Partial<UISetting>): UISetting {
    const preferSceneMode =
        setting.preferSceneMode === SceneMode.CODE ? SceneMode.CODE : SceneMode.WORKBENCH
    return {
        theme:
            setting.theme === 'light' || setting.theme === 'dark' || setting.theme === 'auto'
                ? setting.theme
                : defaultUiSetting.theme,
        animation:
            typeof setting.animation === 'boolean'
                ? setting.animation
                : defaultUiSetting.animation,
        preferSceneMode,
    }
}

let nowUiSetting: UISetting & { load: boolean } = { ...defaultUiSetting, load: false }

const $innerUiSetting = atomWithStorage<UISetting>('uiSetting', defaultUiSetting)

export const $uiSetting = atom<UISetting, UISetting[], void>(
    (get) => normalizeUiSetting(get($innerUiSetting)),
    (get, set, args) => {
        const normalized = normalizeUiSetting(args)
        set($innerUiSetting, normalized)
        nowUiSetting = Object.assign({}, nowUiSetting, normalized)
    },
)

export function getStoredUiSetting(): UISetting {
    if (nowUiSetting.load) {
        return nowUiSetting
    }
    try {
        const stored = localStorage.getItem('uiSetting')

        if (stored) {
            nowUiSetting = { ...normalizeUiSetting(JSON.parse(stored)), load: false }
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
