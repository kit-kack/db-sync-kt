import { useCallback } from 'react'
import { useRevalidator } from 'react-router'
import { $nowScene, type SceneInstance } from '@/store/scene'
import { store } from '@/store'
import { showSceneConfigModal } from '@/pages/config/SceneConfigModal'

/**
 * 场景新增/编辑/复制弹窗。
 * 保存成功后刷新侧边栏场景列表；若编辑的是当前打开的场景，同步更新内存中的名称与分组。
 */
export function useSceneConfigModal() {
    const { revalidate } = useRevalidator()

    return useCallback(
        (sceneId: string, options?: { copyFromSceneId?: string }) => {
            showSceneConfigModal({
                sceneId,
                copyFromSceneId: options?.copyFromSceneId,
                onSaved: (savedScene: SceneInstance) => {
                    const nowScene = store.get($nowScene)
                    if (nowScene?.id === savedScene.id) {
                        store.set($nowScene, {
                            ...nowScene,
                            name: savedScene.name,
                            groupName: savedScene.groupName,
                        })
                    }
                    revalidate()
                },
            })
        },
        [revalidate],
    )
}
