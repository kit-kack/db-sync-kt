import { initAllGroup } from './type'

export const ALL_GROUPS = initAllGroup({
    // 通用数据库同步
    GENERAL_SYNC: {
        component: () => import('@/core/GeneralSync.vue'),
    },
    // 字典生成
    DICT_GEN: {
        component: () => import('@/dict/DictTableModule.vue'),
        lookups: {
            FETCH_DATA: {
                language: 'SQL',
                desc: '拉取字典数据',
            },
            GEN_SQL: {
                language: 'Kotlin',
                desc: '生成字典SQL',
            },
        },
    },
})
