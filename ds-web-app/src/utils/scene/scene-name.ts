import type { SceneInstance } from '@/store/scene'

export function getFullSceneName(scene: SceneInstance) {
    return `${scene.groupName ? `${scene.groupName}/` : ''}${scene.name}`
}
