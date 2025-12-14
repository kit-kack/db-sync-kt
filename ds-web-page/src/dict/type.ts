import type { LookupConfig } from '@/modules/type'
import { DICT_GEN_FETCH_DATA_LOOKUP, type LocalDictItem } from './hooks/useGetDictData'

export interface EnhancedDictItem extends LocalDictItem {
    origin?: LocalDictItem
    state: Record<keyof LocalDictItem, 'success' | 'warning' | null>
}

export const DICT_CODE_STRATEGY_LIST = [
    { value: 'increment', label: '递增' },
    { value: 'pinyin', label: '拼音首字母' },
    { value: 'english', label: '英文单词' },
    { value: 'none', label: '自定义' },
]

type DictCodeStrategy = 'increment' | 'pinyin' | 'english' | 'none'

export interface DictItemGenerateRule {
    sort: {
        /**
         * 递增量
         */
        increment: number
    }
    code: {
        /**
         * 生成策略
         */
        strategy: DictCodeStrategy

        incrementStragety: {
            /**
             * 递增量
             */
            increment: number
            /**
             * 保留几位
             */
            size?: number
        }
    }
}

export type ResolvedDictResult = {
    group: string | null
    dictList: Partial<LocalDictItem>[]
}

export const DICT_GEN_SQL_LOOKUP: LookupConfig = {
    lookup: 'GEN_SQL',
    language: 'kotlin',
    desc: '生成字典SQL',
}

export const DICT_LOOKUP_LIST = [DICT_GEN_FETCH_DATA_LOOKUP, DICT_GEN_SQL_LOOKUP]
