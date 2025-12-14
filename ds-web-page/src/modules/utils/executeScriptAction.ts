import { $module, $scene } from '@/store/scene'
import { $axios } from '@/utils/init-axios'
import { toValue } from 'vue'

/**
 * Execute a query
 */
export function executeQuery(lookup: string, attrs?: Record<string, any>): Promise<any> {
    return $axios
        .post('/api/script/query', {
            sceneId: toValue($scene).id,
            domain: toValue($module),
            lookup,
            attrs,
        })
        .then((res) => res.data)
}

/**
 * Execute a script
 */
export function executeScript(lookup: string, attrs?: Record<string, any>): Promise<string | null> {
    return $axios
        .post('/api/script/execute', {
            sceneId: toValue($scene).id,
            domain: toValue($module),
            lookup,
            attrs,
        })
        .then((res) => res.data)
}
