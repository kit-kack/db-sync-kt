import { $module, $scene } from '@/store/scene'
import { $axios } from '@/utils/init-axios'
import { ref, toValue, watch } from 'vue'
import type { LookupConfig } from '../type'

/**
 * 执行脚本
 */
export function useScriptAction(config: LookupConfig) {
    const loading = ref<boolean>(false)
    const lookup = config.lookup
    watch(
        () => loading.value,
        (val) => {
            console.log(lookup + ' loading', val)
        },
    )
    /**
     * Execute a query
     */
    function query(attrs?: Record<string, any>): Promise<any> {
        loading.value = true
        return $axios
            .post('/api/script/query', {
                sceneId: toValue($scene).id,
                domain: toValue($module),
                lookup,
                attrs,
            })
            .then((res) => {
                loading.value = false
                return res.data
            })
            .catch((err) => {
                loading.value = false
                throw err
            })
    }

    /**
     * Execute a script
     */
    function execute(attrs?: Record<string, any>): Promise<string | null> {
        loading.value = true
        return $axios
            .post('/api/script/execute', {
                sceneId: toValue($scene).id,
                domain: toValue($module),
                lookup,
                attrs,
            })
            .then((res) => {
                loading.value = false
                return res.data
            })
            .catch((err) => {
                loading.value = false
                throw err
            })
    }

    return { query, execute, loading }
}
