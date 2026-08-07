import { sceneApis } from '@/api/scene'
import { store } from '@/store'
import {
    $devDatabase,
    $loadedSceneId,
    $nowConfiguration,
    $nowDebouncedConfiguration,
    $nowRuntimeConf,
    $nowScene,
    $originConfiguration,
    $originRuntimeConf,
    $sceneId,
    $sceneMode,
    $testDatabase,
    type Database,
    SceneMode,
} from '@/store/scene'
import type { LoaderFunctionArgs } from 'react-router'
import type { SceneConfiguration } from './configuration-def'
import { parseJdbcUrl } from './parseJdbcUrl'
import { getStoredUiSetting } from '@/store/ui'

/**
 * 加载场景
 */
export async function loadScene(sceneId: string) {
    const uiSetting = getStoredUiSetting()
    const sceneMode =
        uiSetting.preferSceneMode === SceneMode.CODE ? SceneMode.CODE : SceneMode.VISUAL
    await loadSceneForMode(sceneId, sceneMode)
}

export async function loadSceneForMode(sceneId: string, mode: SceneMode) {
    store.set($sceneMode, mode)
    if (mode === SceneMode.VISUAL) {
        const [scene, configuration, testDatabase, devDatabase] = await Promise.all([
            await sceneApis.details(sceneId),
            await sceneApis.loadConf<SceneConfiguration>(sceneId, 'main'),
            await sceneApis.loadConf<Database>(sceneId, 'test'),
            await sceneApis.loadConf<Database>(sceneId, 'dev'),
        ])
        store.set($nowScene, scene)
        store.set($originConfiguration, scene.configuration)
        store.set($nowConfiguration, scene.configuration)
        store.set($nowRuntimeConf, structuredClone(configuration))
        store.set($originRuntimeConf, configuration)
        store.set($testDatabase, { ...testDatabase, ...parseJdbcUrl(testDatabase) })
        store.set($devDatabase, { ...devDatabase, ...parseJdbcUrl(devDatabase) })
    } else {
        const scene = await sceneApis.details(sceneId)
        store.set($nowScene, scene)
        store.set($originConfiguration, scene.configuration)
        store.set($nowDebouncedConfiguration, scene.configuration, { immediate: true })
    }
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
    if (store.get($sceneMode) === SceneMode.VISUAL) {
        store.set($nowRuntimeConf, structuredClone(store.get($originRuntimeConf)))
    } else {
        store.set($nowConfiguration, store.get($originConfiguration))
    }
}

/**
 * 保存配置
 */
export function saveRuntimeConf() {
    if (store.get($sceneMode) === SceneMode.VISUAL) {
        const configuration = store.get($nowRuntimeConf)
        sceneApis.saveConf(store.get($sceneId), 'main', configuration).then(() => {
            store.set($originRuntimeConf, structuredClone(configuration))
        })
    } else {
        const configuration = store.get($nowConfiguration)
        sceneApis.saveScene({ id: store.get($sceneId), configuration }).then(() => {
            store.set($originConfiguration, structuredClone(configuration))
        })
    }
}
