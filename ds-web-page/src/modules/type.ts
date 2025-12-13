import { type AsyncComponentLoader } from 'vue'

export interface ModuleConfigBase {
    lookup: string
    language: string
    desc: string
}

export interface ModuleConfig extends ModuleConfigBase {
    code?: string
}

export interface ModuleRootTemplate {
    domain: string
    name: string
    desc: string
    profile?: string
    logicProfileList?: string[] | null
    enabled?: boolean
}

export const GENERAL_SYNC_MODULE = 'GENERAL_SYNC'

export const TEMPLATE_MAPPING: Record<string, AsyncComponentLoader> = {
    [GENERAL_SYNC_MODULE]: () => import('@/core/GeneralSync.vue'),
    DICT_GEN: () => import('@/dict/DictTableModule.vue'),
}
