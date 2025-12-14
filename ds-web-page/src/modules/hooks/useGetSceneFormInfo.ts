import { onMounted, ref } from 'vue'
import { GENERAL_SYNC_MODULE, type ModuleRootTemplate } from '../type'
import { $axios } from '@/utils/init-axios'
import { type SceneInstance } from '@/store/scene'

export interface SceneFormInfo {
    templateList: ModuleRootTemplate[]
    groupList: string[]
}

export function useGetSceneFormInfo(instance?: SceneInstance) {
    const sceneFormInfo = ref<SceneFormInfo>({ templateList: [], groupList: [] })

    onMounted(() => {
        const currentModuleList = instance?.moduleList || []
        $axios.get('/api/scene/info').then((res) => {
            const formInfo = res.data as SceneFormInfo
            const remoteModuleTemplateList = formInfo.templateList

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
            sceneFormInfo.value.templateList = remoteModuleTemplateList
            sceneFormInfo.value.groupList = formInfo.groupList
        })
    })

    return { sceneFormInfo }
}
