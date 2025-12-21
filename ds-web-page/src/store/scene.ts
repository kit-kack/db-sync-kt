import { ref } from 'vue'
import { DbSyncStatus } from '@/store/db-sync'
import { useSessionStorage } from '@vueuse/core'
import { ALL_GROUPS } from '@/modules/all-groups'
import type { ModuleRootTemplate } from '@/modules/type'

export interface SceneGroup {
    name: string
    type?: string
    scenes?: SceneInstance[]
}

export interface SceneInstance {
    id: string
    name: string
    groupName?: string
    configuration: string
    local?: SceneInstance
    bgId?: string
    policy?: string
    logoId?: string
    sort?: number
    // runtime property
    runningSessionKey: RunningSessionKey
    status: DbSyncStatus | null
    moduleList?: ModuleRootTemplate[]
}

export const $scene = ref<SceneInstance>({
    id: '',
    name: '',
    configuration: '',
    runningSessionKey: {},
    status: null,
})

export const $module = ref<string>('')

export const $currentScene = useSessionStorage<string>('currentScene', '')

export interface RunningSessionInfo {
    sessionId: string
    execIpAddr: string
}

export type RunningSessionKey = Partial<RunningSessionInfo> & {
    type?: 'self' | 'other'
    sessionCount?: number
}

export interface FilterRuleConfig extends RuleParamConfig {
    search: string
    exact: boolean
    fields: string[]
}

export interface RuleParamConfig {
    param: string
    enabled: boolean
}

export interface RuntimeConfiguration {
    enabled: boolean
    // tableName -> ruleName -> ruleConfig
    rules: Record<string, Record<string, FilterRuleConfig & RuleParamConfig>>
}

export function reloadScene(instance: SceneInstance) {
    $scene.value = { ...instance, status: null, runningSessionKey: {} }
    $currentScene.value = instance.id
    // 重置为默认
    $module.value = ALL_GROUPS.GENERAL_SYNC.group
}
