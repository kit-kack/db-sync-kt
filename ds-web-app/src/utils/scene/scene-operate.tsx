import { sceneApis } from '@/api/scene'
import { store } from '@/store'
import {
    $devDatabase,
    $loadedSceneId,
    $nowRuntimeConf,
    $nowScene,
    $originRuntimeConf,
    $sceneId,
    $testDatabase,
    type Database,
} from '@/store/scene'
import type { LoaderFunctionArgs } from 'react-router'
import type { SceneConfiguration } from './configuration-def'

/**
 * 加载场景
 */
export async function loadScene(sceneId: string) {
    const [scene, configuration, testDatabase, devDatabase] = await Promise.all([
        await sceneApis.details(sceneId),
        await sceneApis.loadConf<SceneConfiguration>(sceneId, 'main'),
        await sceneApis.loadConf<Database>(sceneId, 'test'),
        await sceneApis.loadConf<Database>(sceneId, 'dev'),
    ])
    store.set($nowScene, scene)
    store.set($nowRuntimeConf, structuredClone(configuration))
    store.set($originRuntimeConf, configuration)
    store.set($testDatabase, testDatabase)
    store.set($devDatabase, devDatabase)
    return scene
}

export async function readSceneInClientLoader(loader: LoaderFunctionArgs) {
    const sceneId = loader.params.sceneId
    if (!sceneId) {
        throw new Error('Scene ID is required')
    }
    // is need to load scene
    if (store.get($loadedSceneId) !== sceneId) {
        await loadScene(sceneId)
    }
    return { scene: store.get($nowScene) }
}

/**
 * 还原配置
 */
export function resetRuntimeConf() {
    store.set($nowRuntimeConf, structuredClone(store.get($originRuntimeConf)))
}

/**
 * 保存配置
 */
export function saveRuntimeConf() {
    const configuration = store.get($nowRuntimeConf)
    sceneApis.saveConf(store.get($sceneId), 'main', configuration).then(() => {
        store.set($originRuntimeConf, structuredClone(configuration))
    })
}
