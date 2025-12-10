import { type AsyncComponentLoader } from 'vue'

export interface ModuleConfigBase {
    key: string
    language: string
    desc: string
}

export interface ModuleConfig extends ModuleConfigBase {
    code?: string
}

export interface ModuleRootTemplate {
    key: string
    desc: string
    logicProfileList?: string[] | null
    component: AsyncComponentLoader
    enabled?: boolean
}

export const PRESET_TEMPLATE_LIST: ModuleRootTemplate[] = [
    {
        key: 'GeneralSync',
        desc: '通用同步',
        component: () => import('@/core/GeneralSync.vue'),
    },
    {
        key: 'Dict',
        desc: '字典操作',
        component: () => import('@/dict/DictTableModule.vue'),
    },
]
