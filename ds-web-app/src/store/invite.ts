import { atomWithStorage, createJSONStorage } from 'jotai/utils'
import { store } from '.'

export const $newInvitedSceneList = atomWithStorage<string[]>(
    'new-invited-scene-list',
    [],
    createJSONStorage(() => sessionStorage),
)

/**
 * 保存新邀请的场景
 */
export function saveNewInviteScene(newScene: string) {
    const sceneList = store.get($newInvitedSceneList)
    store.set($newInvitedSceneList, [...sceneList, newScene])
}

/**
 * 移除新邀请的场景
 */
export function removeNewInviteScene(scene: string) {
    const sceneList = store.get($newInvitedSceneList)
    const newSceneList = sceneList.filter((item) => item !== scene)
    store.set($newInvitedSceneList, newSceneList)
}
