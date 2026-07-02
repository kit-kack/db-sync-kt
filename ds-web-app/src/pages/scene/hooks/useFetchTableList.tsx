import { useAtomValue } from 'jotai'
import { $sceneId } from '@/store/scene'
import { sceneApis } from '@/api/scene'
import { useLocalStorageState, useMount } from 'ahooks'
import { useCallback, useState } from 'react'
import type { Table } from '@/utils/scene/database'

/**
 * 查询开发库表列表，优先从本地缓存（时效30分钟）读取
 */
export function useFetchTableList() {
    const sceneId = useAtomValue($sceneId)

    const [localTableCache, setLocalTableCache] = useLocalStorageState<Table[]>(
        `db[${sceneId}]:dev-table-list-cache`,
        { defaultValue: [] },
    )
    const [localTableCacheTime, setLocalTableCacheTime] = useLocalStorageState(
        `db[${sceneId}]:dev-table-list-cache-time`,
        { defaultValue: 0 },
    )
    const [loading, setLoading] = useState(false)

    function isExpired() {
        return Date.now() - localTableCacheTime > 30 * 60 * 1000
    }

    const refreshTableList = useCallback(() => {
        if (!sceneId) return
        setLoading(true)
        sceneApis
            .loadTableList(sceneId, 'DEV')
            .then((data) => {
                console.log('fetch table data', data)
                setLocalTableCache(data || [])
                setLocalTableCacheTime(Date.now())
            })
            .finally(() => {
                setLoading(false)
            })
    }, [sceneId])

    useMount(() => {
        if (isExpired()) {
            refreshTableList()
        }
    })

    return {
        tableList: localTableCache,
        tableListLoading: loading,
        refreshTableList,
    }
}
