import type { LookupConfig } from '@/modules/type'
import { executeQuery } from '@/modules/utils/executeScriptAction'
import { $scene } from '@/store/scene'
import { useLocalStorage } from '@vueuse/core'
import { onMounted, ref, toValue } from 'vue'

export const DICT_GEN_FETCH_DATA_LOOKUP: LookupConfig = {
    lookup: 'FETCH_DATA',
    language: 'sql',
    desc: '拉取字典数据',
}

interface RemoteDictList {
    id?: string
    code: string
    text: string
    sort: number
    gcode: string
    gname: string
}

export interface LocalDictItem {
    id: string
    text: string
    code: string
    sort: number
}

export interface LocalDictGroup {
    name: string
    code: string

    children: LocalDictItem[]
}

/**
 * 优先从缓存（时效30分钟）中取字典数据，如果没有则去数据库中取
 */
export function useGetDictData() {
    const sceneId = toValue($scene).id
    const localDictCacheTimeKey = `${sceneId}-dict-cache-time`
    const localDictCacheDataKey = `${sceneId}-dict-cache-data`
    const localDictCacheData = useLocalStorage<Record<string, LocalDictGroup>>(
        localDictCacheDataKey,
        {},
    )
    const localDictCacheTime = useLocalStorage(localDictCacheTimeKey, 0)
    const dataLoading = ref(false)

    function refreshDictData() {
        dataLoading.value = true
        executeQuery(DICT_GEN_FETCH_DATA_LOOKUP.lookup)
            .then((data) => {
                const list = (data || []) as RemoteDictList[]
                const now = Date.now()
                let count = 0
                // 转换数据结构
                const dictData = list.reduce(
                    (acc, cur) => {
                        const group = acc[cur.gcode] || {
                            name: cur.gname,
                            code: cur.gcode,
                            children: [],
                        }

                        group.children.push({
                            ...cur,
                            id: cur.id || `local-${now}-${count++}`,
                        })
                        acc[cur.gcode] = group
                        return acc
                    },
                    {} as Record<string, LocalDictGroup>,
                )

                // 排序列表
                Object.values(dictData).forEach((group) => {
                    if (group.children) {
                        group.children.sort((a, b) => a.sort - b.sort)
                    } else {
                        group.children = []
                    }
                })
                localDictCacheData.value = dictData
                localDictCacheTime.value = Date.now()
            })
            .finally(() => {
                dataLoading.value = false
            })
    }

    function isExpired() {
        // 判断过期
        const now = Date.now()
        return now - localDictCacheTime.value > 30 * 60 * 1000
    }

    onMounted(() => {
        if (isExpired()) {
            refreshDictData()
        }
    })

    return {
        localDictCacheData,
        localDictCacheTime,
        dataLoading,
        refreshDictData,
        isExpired,
    }
}
