import { $axios } from '@/utils/init-axios'

import { useCallback, useMemo, useState } from 'react'
import type { LookupConfig } from '@/pages/modules/type'
import { getCurrentSceneIdAndModule } from './useGetSceneIdAndModule'

/**
 * 执行脚本
 */
export function useScriptAction(config: LookupConfig) {
    const [loading, setLoading] = useState<boolean>(false)
    const lookup = config.lookup
    const { sceneId, domain } = useMemo(() => {
        return getCurrentSceneIdAndModule()
    }, [config])

    /**
     * Execute a query
     */
    function query(attrs?: Record<string, any>): Promise<any> {
        setLoading(true)
        return $axios
            .post('/api/script/query', {
                sceneId: sceneId,
                domain: domain,
                lookup,
                attrs,
            })
            .then((res) => {
                setLoading(false)
                return res.data
            })
            .catch((err) => {
                setLoading(false)
                throw err
            })
    }

    /**
     * Execute a script
     */
    function execute(attrs?: Record<string, any>): Promise<string | null> {
        setLoading(true)
        return $axios
            .post('/api/script/execute', {
                sceneId: sceneId,
                domain: domain,
                lookup,
                attrs,
            })
            .then((res) => {
                setLoading(false)
                return res.data
            })
            .catch((err) => {
                setLoading(false)
                throw err
            })
    }

    return {
        query: useCallback(query, [config]),
        execute: useCallback(execute, [config]),
        loading,
    }
}
