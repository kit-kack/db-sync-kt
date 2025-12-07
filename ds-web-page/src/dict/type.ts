export interface DictItem {
    id: string
    text: string
    code: string
    sort: number
}

export interface EnhancedDictItem extends DictItem {
    origin?: DictItem
    state: Record<keyof DictItem, 'success' | 'warning' | null>
}

export interface DictGroup<T extends DictItem = DictItem> {
    dictName: string
    dictCode: string
    dictList: T[]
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
