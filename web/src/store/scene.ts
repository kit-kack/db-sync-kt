import { createGlobalState, useLocalStorage } from '@vueuse/core'
import { ref } from 'vue'

export interface SceneInstance {
    id: string
    name: string
    configuration: string
    local?: SceneInstance
    bgId?: string
    policy?: string
    logoId?: string
    sort?: number
}

export interface SceneDetails {
    id: string
    name: string
    bgId?: string
    policy: string
    visible?: boolean
}
export function useLocalSceneList() {
    return createGlobalState(() => useLocalStorage<SceneInstance[]>('sceneList', []))()
}

export const $scene = ref<SceneInstance>({
    id: '',
    name: '',
    configuration: '',
})

export interface RunningSessionInfo {
    sessionId: string
    execIpAddr: string
}

export type RunningSessionKey = Partial<RunningSessionInfo> & {
    type?: 'self' | 'other'
    sessionCount?: number
}
