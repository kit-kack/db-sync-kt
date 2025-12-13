import { onMounted, ref } from 'vue'
import { GENERAL_SYNC_MODULE, type ModuleRootTemplate } from '../type'
import { $axios } from '@/utils/init-axios'
import { type SceneInstance } from '@/store/scene'

export function useGetModuleTemplateList(instance?: SceneInstance) {
    const moduleTemplateList = ref<ModuleRootTemplate[]>([])

    onMounted(() => {
        const currentModuleList = instance?.moduleList || []
        $axios.get('/api/template/all').then((res) => {
            const remoteModuleTemplateList = res.data as ModuleRootTemplate[]

            for (const moduleRootTemplate of remoteModuleTemplateList) {
                const currentModule = currentModuleList.find(
                    (item) => item.domain === moduleRootTemplate.domain,
                )
                moduleRootTemplate.enabled =
                    moduleRootTemplate.domain === GENERAL_SYNC_MODULE || currentModule !== undefined
                if (currentModule) {
                    moduleRootTemplate.profile = currentModule.profile
                }
            }
            moduleTemplateList.value = remoteModuleTemplateList
        })
    })

    return { moduleTemplateList }
}
