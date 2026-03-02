import { useScriptAction } from '@/hooks/useScriptAction'
import { ALL_GROUPS } from '../../all-groups'
import { useAtomValue } from 'jotai'
import { $sceneId } from '@/store/scene'
import { useLocalStorageState, useMount } from 'ahooks'
import { useCallback } from 'react'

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
    const sceneId = useAtomValue($sceneId)
    const { query, loading } = useScriptAction(ALL_GROUPS.DICT_GEN.lookups.FETCH_DATA)

    const [localDictCacheData, setLocalDictCacheData] = useLocalStorageState<
        Record<string, LocalDictGroup>
    >(`db[${sceneId}]:dict-gen-cache-data`, {
        defaultValue: {},
    })
    const [localDictCacheTime, setLocalDictCacheTime] = useLocalStorageState(
        `db[${sceneId}]:dict-gen-cache-time`,
        {
            defaultValue: 0,
        },
    )

    function isExpired() {
        // 判断过期
        const now = Date.now()
        return now - localDictCacheTime > 30 * 60 * 1000
    }

    const refreshDictData = useCallback(() => {
        query().then((data) => {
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
            setLocalDictCacheData(dictData)
            setLocalDictCacheTime(Date.now())
        })
    }, [query])

    useMount(() => {
        if (isExpired()) {
            refreshDictData()
        }
    })

    return {
        localDictCacheData,
        localDictCacheTime,
        dataLoading: loading,
        refreshDictData,
    }
}
