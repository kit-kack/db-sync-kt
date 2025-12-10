import { onMounted, ref } from 'vue'
import { type ModuleRootTemplate, PRESET_TEMPLATE_LIST } from '../type'
import { $axios } from '@/utils/init-axios'
import { $scene } from '@/store/scene'

export function useGetModuleTemplateList() {
    const moduleTemplateList = ref<ModuleRootTemplate[]>([])

    onMounted(() => {
        const currentModuleList = $scene.value.moduleList || []
        $axios.get('/api/template/all').then((res) => {
            const fullModuleTemplateList: ModuleRootTemplate[] = []
            const remoteModuleTemplateList = res.data as ModuleRootTemplate[]

            for (const moduleRootTemplate of PRESET_TEMPLATE_LIST) {
                const remoteModuleTemplate = remoteModuleTemplateList.find(
                    (item) => item.key === moduleRootTemplate.key,
                )
                const newModuleTemplate = {
                    ...remoteModuleTemplate,
                    ...moduleRootTemplate,
                    enabled:
                        currentModuleList.findIndex(
                            (item) => item.key === moduleRootTemplate.key,
                        ) !== -1,
                }
                fullModuleTemplateList.push(newModuleTemplate)
            }
            moduleTemplateList.value = fullModuleTemplateList
        })
    })

    return { moduleTemplateList }
}
