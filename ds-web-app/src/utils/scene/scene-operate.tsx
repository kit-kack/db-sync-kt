import { sceneApis } from '@/api/scene'
import { store } from '@/store'
import {
    $canEditScene,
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
import { notifications } from '@mantine/notifications'

/**
 * 加载场景
 */
export async function loadScene(sceneId: string) {
    const uiSetting = getStoredUiSetting()
    const preferredMode = uiSetting.preferSceneMode
    const sceneMode =
        preferredMode === SceneMode.CODE || preferredMode === SceneMode.WORKBENCH
            ? preferredMode
            : SceneMode.VISUAL
    await loadSceneForMode(sceneId, sceneMode)
}

export async function loadSceneForMode(sceneId: string, mode: SceneMode) {
    if (mode !== SceneMode.CODE) {
        const [scene, configuration, testDatabase, devDatabase] = await Promise.all([
            await sceneApis.details(sceneId),
            await sceneApis.loadConf<SceneConfiguration>(sceneId, 'main'),
            await sceneApis.loadConf<Database>(sceneId, 'test'),
            await sceneApis.loadConf<Database>(sceneId, 'dev'),
        ])
        store.set($sceneMode, mode)
        store.set($nowScene, scene)
        store.set($originConfiguration, scene.configuration)
        store.set($nowConfiguration, scene.configuration)
        store.set($nowRuntimeConf, structuredClone(configuration))
        store.set($originRuntimeConf, configuration)
        store.set($testDatabase, { ...testDatabase, ...parseJdbcUrl(testDatabase) })
        store.set($devDatabase, { ...devDatabase, ...parseJdbcUrl(devDatabase) })
    } else {
        const scene = await sceneApis.details(sceneId)
        store.set($sceneMode, mode)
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
    if (store.get($sceneMode) !== SceneMode.CODE) {
        store.set($nowRuntimeConf, structuredClone(store.get($originRuntimeConf)))
    } else {
        store.set($nowConfiguration, store.get($originConfiguration))
    }
}

/**
 * 保存配置
 */
export function saveRuntimeConf() {
    // 每个场景单独控制编辑保存权限，只读用户不允许保存
    if (!store.get($canEditScene)) {
        notifications.show({
            title: '保存失败',
            message: '无编辑保存权限，请联系管理员开通该场景的编辑权限',
            color: 'red',
        })
        return
    }
    if (store.get($sceneMode) !== SceneMode.CODE) {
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
